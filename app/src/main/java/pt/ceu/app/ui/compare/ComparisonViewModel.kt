package pt.ceu.app.ui.compare

import pt.ceu.app.domain.i18n.tr
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.SourceAvailability
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.ModelForecastResult
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.util.Agreement
import pt.ceu.app.domain.util.ModelComparison
import pt.ceu.app.domain.util.suspendRunCatching
import pt.ceu.app.ui.common.SessionStore
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.fullLabel
import pt.ceu.app.ui.common.key

enum class ComparisonParameter(private val labelPt: String, private val labelEn: String) {
    TEMPERATURE("Temperatura", "Temperature"),
    PRECIPITATION("Precipitação", "Precipitation"),
    WIND("Vento", "Wind");

    val label: String get() = tr(labelPt, labelEn)
}

enum class ComparisonRange(private val labelPt: String, private val labelEn: String) {
    HOURS_48("48 horas", "48 hours"),
    DAYS_10("10 dias", "10 days");

    val label: String get() = tr(labelPt, labelEn)
}

enum class ChartKind { LINE, BAR }

data class ComparisonUiState(
    val locationName: String = "",
    val parameter: ComparisonParameter = ComparisonParameter.TEMPERATURE,
    val range: ComparisonRange = ComparisonRange.HOURS_48,
    val modelOptions: List<ModelOptionUi> = emptyList(),
    val isLoading: Boolean = true,
    val chart: ChartUi? = null,
    val agreement: AgreementUi? = null,
    /** Models that failed: "GFS (Windy): chave inválida…" */
    val errors: List<String> = emptyList(),
    val message: String? = null,
)

data class ModelOptionUi(
    val model: WeatherModel,
    val label: String,
    val selected: Boolean,
    val enabled: Boolean,
    /** Series colour index (only when selected). */
    val colorIndex: Int?,
)

data class ChartUi(
    val kind: ChartKind,
    /** "°", "mm", "mm/h", "km/h" */
    val unit: String,
    val xLabels: List<String>,
    val series: List<ChartSeriesUi>,
    val yMin: Double,
    val yMax: Double,
    /** Point of largest divergence, to highlight in the chart. */
    val highlightIndex: Int?,
    val highlightLabel: String?,
    val contentDescription: String,
)

data class ChartSeriesUi(
    val model: WeatherModel,
    val label: String,
    val colorIndex: Int,
    /** Already in the user's units; null = no data at that point. */
    val values: List<Double?>,
)

data class AgreementUi(val level: Agreement, val title: String, val detail: String)

@HiltViewModel
class ComparisonViewModel @Inject constructor(
    private val locationRepo: LocationRepository,
    private val forecastRepo: ForecastRepository,
    settings: SettingsRepository,
    private val registry: ProviderRegistry,
    private val session: SessionStore,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val requestedLocationId: Long? = savedState.get<Long>(ARG_LOCATION_ID)

    private val location = MutableStateFlow<SavedLocation?>(null)
    private val parameter = MutableStateFlow(ComparisonParameter.TEMPERATURE)
    private val range = MutableStateFlow(ComparisonRange.HOURS_48)
    /** Keys of the selected models, in selection order (defines the colours). */
    private val selection = MutableStateFlow<List<String>>(emptyList())
    private val results = MutableStateFlow<Map<String, ModelForecastResult>>(emptyMap())
    private val loading = MutableStateFlow(true)
    private val message = MutableStateFlow<String?>(null)

    private data class Inputs(
        val location: SavedLocation?,
        val parameter: ComparisonParameter,
        val range: ComparisonRange,
        val selection: List<String>,
        val results: Map<String, ModelForecastResult>,
    )

    val uiState: StateFlow<ComparisonUiState> =
        combine(
            combine(location, parameter, range, selection, results) { l, p, r, s, res -> Inputs(l, p, r, s, res) },
            registry.availability(),
            settings.preferences,
            loading,
            message,
        ) { inputs, availability, prefs, isLoading, msg ->
            build(inputs, availability, prefs, isLoading, msg)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ComparisonUiState())

    init {
        viewModelScope.launch {
            val locations = locationRepo.locations.first()
            val loc = locations.firstOrNull { it.id == requestedLocationId } ?: locations.firstOrNull()
            location.value = loc
            if (loc == null) {
                loading.value = false
                message.value = tr("Adiciona uma localização para comparar modelos.", "Add a location to compare models.")
                return@launch
            }
            selection.value = defaultSelection(session.activeModel.first(), registry.availability().first())
            loadMissing()
        }
    }

    fun setParameter(value: ComparisonParameter) {
        parameter.value = value
    }

    fun setRange(value: ComparisonRange) {
        range.value = value
    }

    fun toggleModel(model: WeatherModel) {
        val key = model.key
        val current = selection.value
        if (key in current) {
            selection.value = current - key
            return
        }
        if (current.size >= MAX_MODELS) {
            message.value = tr("Podes comparar até $MAX_MODELS modelos de cada vez.", "You can compare up to $MAX_MODELS models at a time.")
            return
        }
        message.value = null
        selection.value = current + key
        viewModelScope.launch { loadMissing() }
    }

    /** Requests all selected models again ("Atualizar" button). */
    fun retry() {
        results.value = emptyMap()
        message.value = null
        viewModelScope.launch { loadMissing() }
    }

    private suspend fun loadMissing() {
        val loc = location.value ?: return
        val allModels = registry.sources.flatMap { registry.provider(it).models }
        val missing = selection.value
            .filter { it !in results.value }
            .mapNotNull { key -> allModels.firstOrNull { it.key == key } }
        if (missing.isEmpty()) {
            loading.value = false
            return
        }
        loading.value = true
        val loaded = suspendRunCatching { forecastRepo.compare(loc, missing) }.getOrElse { e ->
            message.value = e.message ?: tr("Erro ao obter previsões.", "Could not get the forecasts.")
            emptyList()
        }
        results.update { it + loaded.associateBy { r -> r.model.key } }
        loading.value = false
    }

    private fun defaultSelection(active: WeatherModel, availability: List<SourceAvailability>): List<String> {
        // The Open-Meteo blend and the main model of each other configured source.
        val configured = availability.filter { it.isConfigured }
        val preferred = configured.sortedBy { it.source != ForecastSource.OPEN_METEO }.mapNotNull { it.models.firstOrNull() }
        return (listOf(active) + preferred)
            .map { it.key }
            .distinct()
            .take(MAX_MODELS)
    }

    // ---------- State building ----------

    private fun build(
        inputs: Inputs,
        availability: List<SourceAvailability>,
        prefs: UserPreferences,
        isLoading: Boolean,
        msg: String?,
    ): ComparisonUiState {
        val fmt = UnitFormatter(prefs.temperatureUnit, prefs.windSpeedUnit)
        val options = availability.flatMap { a ->
            a.models.map { m ->
                val index = inputs.selection.indexOf(m.key)
                ModelOptionUi(m, label(m), index >= 0, a.isConfigured, index.takeIf { it >= 0 })
            }
        }
        val selected = inputs.selection.mapNotNull { inputs.results[it] }
        val forecasts = selected.mapNotNull { r -> r.forecast?.let { r.model to it } }
        val errors = selected.mapNotNull { r -> r.error?.let { "${label(r.model)}: ${it.message}" } }

        val chart = if (forecasts.isEmpty()) null else chart(inputs, forecasts, fmt)
        val agreement = chart?.let { agreement(inputs, forecasts, fmt) }

        return ComparisonUiState(
            locationName = inputs.location?.name.orEmpty(),
            parameter = inputs.parameter,
            range = inputs.range,
            modelOptions = options,
            isLoading = isLoading,
            chart = chart,
            agreement = agreement,
            errors = errors,
            message = msg ?: if (!isLoading && inputs.selection.size < 2) tr("Escolhe pelo menos dois modelos.", "Pick at least two models.") else null,
        )
    }

    /** Shared X axis and series in domain units (°C, mm or mm/h, km/h). */
    private class Aligned(val labels: List<String>, val raw: List<List<Double?>>, val zone: ZoneId)

    private fun align(inputs: Inputs, forecasts: List<Pair<WeatherModel, Forecast>>): Aligned {
        val zone = forecasts.first().second.timeZone
        val now = Instant.now()
        return when (inputs.range) {
            ComparisonRange.HOURS_48 -> {
                val limit = now.plus(Duration.ofHours(48))
                val times = forecasts.flatMap { (_, f) -> f.hourly.map { it.time } }
                    .filter { it.isBefore(limit) }
                    .distinct()
                    .sorted()
                val labels = times.map { t ->
                    val local = t.atZone(zone)
                    if (local.hour == 0) TimeFormat.shortDay(local.toLocalDate(), now.atZone(zone).toLocalDate())
                    else TimeFormat.hour(t, zone)
                }
                val raw = forecasts.map { (_, f) ->
                    val byTime = f.hourly.withIndex().associate { (i, h) ->
                        val value = when (inputs.parameter) {
                            ComparisonParameter.TEMPERATURE -> h.temperatureC
                            ComparisonParameter.WIND -> h.windSpeedKmh
                            ComparisonParameter.PRECIPITATION -> h.precipitationMm?.let { mm ->
                                // Rate (mm/h) to compare models with 1 h and 3 h steps.
                                val prev = f.hourly.getOrNull(i - 1)?.time
                                val next = f.hourly.getOrNull(i + 1)?.time
                                val stepH = when {
                                    prev != null -> Duration.between(prev, h.time).toMinutes() / 60.0
                                    next != null -> Duration.between(h.time, next).toMinutes() / 60.0
                                    else -> 1.0
                                }.coerceAtLeast(0.25)
                                mm / stepH
                            }
                        }
                        h.time to value
                    }
                    times.map { byTime[it] }
                }
                Aligned(labels, raw, zone)
            }
            ComparisonRange.DAYS_10 -> {
                val today = now.atZone(zone).toLocalDate()
                val dates = forecasts.flatMap { (_, f) -> f.daily.map { it.date } }.distinct().sorted()
                val raw = forecasts.map { (_, f) ->
                    val byDate = f.daily.associate { d ->
                        d.date to when (inputs.parameter) {
                            ComparisonParameter.TEMPERATURE -> d.maxC
                            ComparisonParameter.PRECIPITATION -> d.precipitationSumMm
                            ComparisonParameter.WIND -> d.windSpeedMaxKmh
                        }
                    }
                    dates.map { byDate[it] }
                }
                Aligned(dates.map { TimeFormat.shortDay(it, today) }, raw, zone)
            }
        }
    }

    private fun chart(inputs: Inputs, forecasts: List<Pair<WeatherModel, Forecast>>, fmt: UnitFormatter): ChartUi {
        val aligned = align(inputs, forecasts)
        val convert: (Double) -> Double = when (inputs.parameter) {
            ComparisonParameter.TEMPERATURE -> fmt::tempValue
            ComparisonParameter.WIND -> fmt::windValue
            ComparisonParameter.PRECIPITATION -> { v -> v }
        }
        val series = forecasts.mapIndexed { i, (model, _) ->
            ChartSeriesUi(
                model = model,
                label = label(model),
                colorIndex = inputs.selection.indexOf(model.key).coerceAtLeast(0),
                values = aligned.raw[i].map { it?.let(convert) },
            )
        }
        val all = series.flatMap { it.values.filterNotNull() }
        val kind = if (inputs.parameter == ComparisonParameter.PRECIPITATION) ChartKind.BAR else ChartKind.LINE
        val yMin = if (kind == ChartKind.BAR) 0.0 else (all.minOrNull() ?: 0.0)
        val yMax = (all.maxOrNull() ?: 1.0).let { if (it <= yMin) yMin + 1.0 else it }

        val stats = analyze(inputs, aligned.raw)
        val highlightLabel = stats.maxSpreadIndex?.let { idx ->
            tr("Maior diferença: ${formatSpread(inputs, stats.maxSpread, fmt)} (${aligned.labels[idx]})", "Largest difference: ${formatSpread(inputs, stats.maxSpread, fmt)} (${aligned.labels[idx]})")
        }
        return ChartUi(
            kind = kind,
            unit = unitLabel(inputs, fmt),
            xLabels = aligned.labels,
            series = series,
            yMin = yMin,
            yMax = yMax,
            highlightIndex = stats.maxSpreadIndex,
            highlightLabel = highlightLabel,
            contentDescription = tr(
                "Gráfico de ${inputs.parameter.label.lowercase()} para ${series.size} modelos, ",
                "Chart of ${inputs.parameter.label.lowercase()} for ${series.size} models, ",
            ) + inputs.range.label + ". " + (highlightLabel ?: ""),
        )
    }

    private fun agreement(inputs: Inputs, forecasts: List<Pair<WeatherModel, Forecast>>, fmt: UnitFormatter): AgreementUi? {
        if (forecasts.size < 2) return null
        val stats = analyze(inputs, align(inputs, forecasts).raw)
        val mean = formatSpread(inputs, stats.meanSpread, fmt)
        return when (stats.agreement) {
            Agreement.AGREE -> AgreementUi(Agreement.AGREE, tr("Os modelos concordam", "The models agree"), tr("Diferença média de $mean entre modelos.", "Mean difference of $mean between models."))
            Agreement.SOME -> AgreementUi(Agreement.SOME, tr("Alguma divergência", "Some divergence"), tr("Diferença média de $mean; confiança moderada.", "Mean difference of $mean; moderate confidence."))
            Agreement.LARGE -> AgreementUi(Agreement.LARGE, tr("Grande divergência", "Large divergence"), tr("Diferença média de $mean: previsão incerta.", "Mean difference of $mean: uncertain forecast."))
        }
    }

    private fun analyze(inputs: Inputs, raw: List<List<Double?>>) = when (inputs.parameter) {
        ComparisonParameter.TEMPERATURE -> ModelComparison.analyze(raw, 1.5, 3.5)
        ComparisonParameter.WIND -> ModelComparison.analyze(raw, 6.0, 12.0)
        ComparisonParameter.PRECIPITATION ->
            if (inputs.range == ComparisonRange.HOURS_48) ModelComparison.analyze(raw, 0.5, 1.5)
            else ModelComparison.analyze(raw, 2.0, 6.0)
    }

    private fun formatSpread(inputs: Inputs, value: Double, fmt: UnitFormatter): String = when (inputs.parameter) {
        ComparisonParameter.TEMPERATURE -> fmt.tempDelta(value)
        ComparisonParameter.WIND -> fmt.wind(value)
        ComparisonParameter.PRECIPITATION ->
            fmt.precipitation(value) + if (inputs.range == ComparisonRange.HOURS_48) "/h" else ""
    }

    private fun unitLabel(inputs: Inputs, fmt: UnitFormatter): String = when (inputs.parameter) {
        ComparisonParameter.TEMPERATURE -> "°"
        ComparisonParameter.WIND -> fmt.windUnitLabel
        ComparisonParameter.PRECIPITATION -> if (inputs.range == ComparisonRange.HOURS_48) "mm/h" else "mm"
    }

    private fun label(model: WeatherModel): String = model.fullLabel

    companion object {
        const val ARG_LOCATION_ID = "locationId"
        const val MAX_MODELS = 5
    }
}
