package pt.ceu.app.ui.settings

import pt.ceu.app.domain.i18n.tr
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pt.ceu.app.data.remote.openmeteo.OpenMeteoApi
import pt.ceu.app.domain.model.ModelCatalog
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.util.ConditionRules
import pt.ceu.app.ui.common.UnitFormatter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.ceu.app.data.update.AppUpdate
import pt.ceu.app.data.update.AppUpdater
import pt.ceu.app.data.update.UpdateCheck
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.SourceAvailability
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.ui.common.SessionStore

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data object NoReleases : UpdateUi
    data class Available(val update: AppUpdate) : UpdateUi
    /** [progress] from 0 to 1, or null while the size is unknown. */
    data class Downloading(val version: String, val progress: Float?) : UpdateUi
    /** Downloaded; [needsPermission] after sending the user to allow installs from this app. */
    data class Ready(val version: String, val needsPermission: Boolean = false) : UpdateUi
    data class Failed(val message: String) : UpdateUi
}

data class AttributionUi(val name: String, val text: String, val url: String)

/** Current weather from one forecast model, for the source list ("12°", "Aguaceiros"). */
data class ModelPreview(val temperature: String, val condition: String?)

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val attributions: List<AttributionUi> = attributions(),
    val previews: Map<String, ModelPreview> = emptyMap(),
    /** Name of the place the previews are for. */
    val previewPlace: String? = null,
)

/** Everything the settings pages can ask for (the view model, or a fake in screenshot tests). */
interface SettingsActions {
    fun updatePreferences(transform: (UserPreferences) -> UserPreferences)
    fun setTheme(theme: ThemePreference)
    fun setRainAlertsEnabled(enabled: Boolean)
    fun loadModelPreviews()
    fun checkForUpdates()
    fun downloadUpdate()
    fun cancelDownload()
    fun installUpdate()
}

private fun attributions(): List<AttributionUi> =
    ForecastSource.entries.map { AttributionUi(it.displayName, it.attribution, it.attributionUrl) } +
        listOf(
            AttributionUi("OpenStreetMap", tr("Mapa © contribuidores do OpenStreetMap (ODbL).", "Map © OpenStreetMap contributors (ODbL)."), "https://www.openstreetmap.org/copyright"),
        )

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val updater: AppUpdater,
    private val locations: LocationRepository,
    private val forecasts: ForecastRepository,
    private val registry: ProviderRegistry,
    private val openMeteo: OpenMeteoApi,
) : ViewModel(), SettingsActions {

    private val previews = MutableStateFlow<Pair<String?, Map<String, ModelPreview>>>(null to emptyMap())
    private var previewsJob: Job? = null

    private val update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val updateState: StateFlow<UpdateUi> = update.asStateFlow()
    private var downloadJob: Job? = null
    private var downloadedApk: File? = null

    val uiState: StateFlow<SettingsUiState> =
        combine(settings.preferences, previews) { prefs, (place, map) ->
            SettingsUiState(preferences = prefs, previews = map, previewPlace = place)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    override fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch { settings.update(transform) }
    }

    /**
     * Current temperature from every model for the first place in the list: IPMA from the cache,
     * the others in a single Open-Meteo request. Failing quietly just leaves the list without temperatures.
     */
    override fun loadModelPreviews() {
        if (previewsJob?.isActive == true || previews.value.second.isNotEmpty()) return
        previewsJob = viewModelScope.launch {
            val place = locations.locations.first().firstOrNull() ?: return@launch
            val prefs = settings.preferences.first()
            val fmt = UnitFormatter.from(prefs)
            val map = mutableMapOf<String, ModelPreview>()
            runCatching {
                forecasts.observeCached(place, registry.model(ForecastSource.IPMA, ModelCatalog.IPMA)).first()?.let {
                    if (it.source == ForecastSource.IPMA) map[ModelCatalog.IPMA] = ModelPreview(fmt.temp(it.current.temperatureC), it.current.condition.label)
                }
            }
            val others = ModelCatalog.entries.map { it.id }.filter { it != ModelCatalog.IPMA }
            try {
                val json = openMeteo.currentByModel(place.latitude, place.longitude, others.joinToString(","))
                val current = json["current"]?.jsonObject
                others.forEach { id ->
                    val t = current?.get("temperature_2m_$id")?.jsonPrimitive?.doubleOrNull
                        ?: current?.get("temperature_2m")?.jsonPrimitive?.doubleOrNull?.takeIf { others.size == 1 }
                    val code = current?.get("weather_code_$id")?.jsonPrimitive?.doubleOrNull
                    if (t != null) map[id] = ModelPreview(fmt.temp(t), code?.toInt()?.let { ConditionRules.fromWmo(it).label })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No network or a model without data: the list just has no temperatures.
            }
            previews.value = place.name to map
        }
    }

    override fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settings.setTheme(theme) }
    }

    /** The UI requests POST_NOTIFICATIONS (Android 13+) before enabling. */
    override fun setRainAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setRainAlertsEnabled(enabled) }
    }

    override fun checkForUpdates() {
        if (update.value is UpdateUi.Checking || update.value is UpdateUi.Downloading) return
        viewModelScope.launch {
            update.value = UpdateUi.Checking
            update.value = try {
                when (val result = updater.check()) {
                    UpdateCheck.UpToDate -> UpdateUi.UpToDate
                    UpdateCheck.NoReleases -> UpdateUi.NoReleases
                    is UpdateCheck.Available -> UpdateUi.Available(result.update)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateUi.Failed(
                    tr(
                        "Não foi possível procurar atualizações. Verifique a ligação à internet.",
                        "Could not check for updates. Check your internet connection.",
                    ),
                )
            }
        }
    }

    /** Downloads the update and opens the installer as soon as it is ready. */
    override fun downloadUpdate() {
        val target = (update.value as? UpdateUi.Available)?.update ?: return
        downloadJob = viewModelScope.launch {
            update.value = UpdateUi.Downloading(target.version, 0f)
            try {
                downloadedApk = updater.download(target) { progress ->
                    update.value = UpdateUi.Downloading(target.version, progress)
                }
                update.value = UpdateUi.Ready(target.version)
                installUpdate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                update.value = UpdateUi.Failed(
                    tr("A transferência falhou. Tente novamente.", "The download failed. Try again."),
                )
            }
        }
    }

    override fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        update.value = UpdateUi.Idle
    }

    override fun installUpdate() {
        val apk = downloadedApk ?: return
        val version = (update.value as? UpdateUi.Ready)?.version ?: return
        if (updater.canInstall()) {
            update.value = UpdateUi.Ready(version)
            updater.install(apk)
        } else {
            // The system asks once to allow installs from this app; then the user taps Install again.
            update.value = UpdateUi.Ready(version, needsPermission = true)
            updater.openInstallPermissionSettings()
        }
    }
}
