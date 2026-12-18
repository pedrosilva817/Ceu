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

sealed interface KeyCheck {
    data object Idle : KeyCheck
    data object Checking : KeyCheck
    data object Valid : KeyCheck
    data class Invalid(val message: String) : KeyCheck
}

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

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val sources: List<SourceAvailability> = emptyList(),
    val defaultModel: WeatherModel? = null,
    /** A usable key exists (from the user or from local.properties). */
    val windyKeyConfigured: Boolean = false,
    /** The key was entered in Settings (it can be removed). */
    val hasCustomWindyKey: Boolean = false,
    val keyCheck: KeyCheck = KeyCheck.Idle,
    val attributions: List<AttributionUi> = attributions(),
)

private fun attributions(): List<AttributionUi> =
    ForecastSource.entries.map { AttributionUi(it.displayName, it.attribution, it.attributionUrl) } +
        listOf(
            AttributionUi("OpenStreetMap", tr("Mapa © contribuidores do OpenStreetMap (ODbL).", "Map © OpenStreetMap contributors (ODbL)."), "https://www.openstreetmap.org/copyright"),
        )

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val registry: ProviderRegistry,
    private val session: SessionStore,
    private val updater: AppUpdater,
) : ViewModel() {

    private val update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val updateState: StateFlow<UpdateUi> = update.asStateFlow()
    private var downloadJob: Job? = null
    private var downloadedApk: File? = null

    private val keyCheck = MutableStateFlow<KeyCheck>(KeyCheck.Idle)

    val uiState: StateFlow<SettingsUiState> =
        combine(
            settings.preferences,
            registry.availability(),
            settings.windyKeyConfigured,
            settings.hasCustomWindyKey,
            keyCheck,
        ) { prefs, sources, configured, custom, check ->
            SettingsUiState(
                preferences = prefs,
                sources = sources,
                defaultModel = registry.model(prefs.defaultSource, prefs.defaultModelId),
                windyKeyConfigured = configured,
                hasCustomWindyKey = custom,
                keyCheck = check,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /** Also becomes the session's active model, so the change takes effect immediately. */
    fun setDefaultModel(model: WeatherModel) {
        viewModelScope.launch { settings.setDefaultModel(model) }
        session.selectModel(model)
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch { settings.setTemperatureUnit(unit) }
    }

    fun setWindSpeedUnit(unit: WindSpeedUnit) {
        viewModelScope.launch { settings.setWindSpeedUnit(unit) }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settings.setTheme(theme) }
    }

    /** The UI requests POST_NOTIFICATIONS (Android 13+) before enabling. */
    fun setRainAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setRainAlertsEnabled(enabled) }
    }

    /** Saves the key and tests it with a real request (GFS in Lisbon). */
    fun saveWindyKey(key: String) {
        viewModelScope.launch {
            settings.setWindyApiKey(key)
            if (key.isBlank()) {
                keyCheck.value = KeyCheck.Idle
                return@launch
            }
            keyCheck.value = KeyCheck.Checking
            val windy = registry.provider(ForecastSource.WINDY)
            keyCheck.value = try {
                windy.getForecast(TEST_LAT, TEST_LON, windy.defaultModel)
                KeyCheck.Valid
            } catch (e: WeatherError) {
                KeyCheck.Invalid(e.message.orEmpty())
            }
        }
    }

    fun checkForUpdates() {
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
    fun downloadUpdate() {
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

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        update.value = UpdateUi.Idle
    }

    fun installUpdate() {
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

    fun clearWindyKey() {
        viewModelScope.launch {
            settings.setWindyApiKey(null)
            keyCheck.value = KeyCheck.Idle
        }
    }

    private companion object {
        const val TEST_LAT = 38.72
        const val TEST_LON = -9.14
    }
}
