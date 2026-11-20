package pt.ceu.app.ui.compare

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

enum class ComparisonParameter(val label: String) {
    TEMPERATURE("Temperatura"),
    PRECIPITATION("Precipitação"),
    WIND("Vento"),
}

enum class ComparisonRange(val label: String) {
    HOURS_48("48 horas"),
    DAYS_10("10 dias"),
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
    /** Modelos que falharam: "GFS (Windy): chave inválida…" */
    val errors: List<String> = emptyList(),
    val message: String? = null,
)

data class ModelOptionUi(
    val model: WeatherModel,
    val label: String,
    val selected: Boolean,
    val enabled: Boolean,
    /** Índice da cor da série (só quando selecionado). */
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
    /** Ponto de maior divergência, para realçar no gráfico. */
    val highlightIndex: Int?,
    val highlightLabel: String?,
    val contentDescription: String,
)

data class ChartSeriesUi(
    val model: WeatherModel,
    val label: String,
    val colorIndex: Int,
    /** Já nas unidades do utilizador; null = sem dado nesse ponto. */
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
    /** Chaves dos modelos selecionados, pela ordem de seleção (define as cores). */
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
                message.value = "Adiciona uma localização para comparar modelos."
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
            message.value = "Podes comparar até $MAX_MODELS modelos de cada vez."
            return
        }
        message.value = null
        selection.value = current + key
        viewModelScope.launch { loadMissing() }
    }

    /** Volta a pedir todos os modelos selecionados (botão "Atualizar"). */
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
            message.value = e.message ?: "Erro ao obter previsões."
            emptyList()
        }
        results.update { it + loaded.associateBy { r -> r.model.key } }
        loading.value = false
    }

    private fun defaultSelection(active: WeatherModel, availability: List<SourceAvailability>): List<String> {
        val openMeteo = availability.firstOrNull { it.source == ForecastSource.OPEN_METEO }?.models.orEmpty()
        val preferred = listOf("ecmwf_ifs025", "gfs_seamless", "icon_seamless")
            .mapNotNull { id -> openMeteo.firstOrNull { it.id == id } }
        val configured = availability.filter { it.isConfigured }.map { it.source }.toSet()
        return (listOf(active) + preferred)
            .filter { it.source in configured && it.id != "best_match" || it == active }
            .map { it.key }
            .distinct()
            .take(MAX_MODELS)
    }

    // ---------- Construção do estado ----------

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
            message = msg ?: if (!isLoading && inputs.selection.size < 2) "Escolhe pelo menos dois modelos." else null,
        )
    }

    /** Eixo X comum e séries em unidades do domínio (°C, mm ou mm/h, km/h). */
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
                                // Taxa (mm/h) para comparar modelos com passos de 1 h e de 3 h.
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
            "Maior diferença: ${formatSpread(inputs, stats.maxSpread, fmt)} (${aligned.labels[idx]})"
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
            contentDescription = "Gráfico de ${inputs.parameter.label.lowercase()} para ${series.size} modelos, " +
                inputs.range.label + ". " + (highlightLabel ?: ""),
        )
    }

    private fun agreement(inputs: Inputs, forecasts: List<Pair<WeatherModel, Forecast>>, fmt: UnitFormatter): AgreementUi? {
        if (forecasts.size < 2) return null
        val stats = analyze(inputs, align(inputs, forecasts).raw)
        val mean = formatSpread(inputs, stats.meanSpread, fmt)
        return when (stats.agreement) {
            Agreement.AGREE -> AgreementUi(Agreement.AGREE, "Os modelos concordam", "Diferença média de $mean entre modelos.")
            Agreement.SOME -> AgreementUi(Agreement.SOME, "Alguma divergência", "Diferença média de $mean; confiança moderada.")
            Agreement.LARGE -> AgreementUi(Agreement.LARGE, "Grande divergência", "Diferença média de $mean: previsão incerta.")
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
