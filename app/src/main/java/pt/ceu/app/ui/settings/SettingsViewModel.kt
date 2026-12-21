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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.ceu.app.data.update.AppUpdate
import pt.ceu.app.data.update.AppUpdater
import pt.ceu.app.data.update.UpdateCheck
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.repository.SettingsRepository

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
    val attributions: List<AttributionUi> = attributions(),
)

/** Everything the settings page can ask for (the view model, or a fake in screenshot tests). */
interface SettingsActions {
    fun setRainAlertsEnabled(enabled: Boolean)
    fun checkForUpdates()
    fun downloadUpdate()
    fun cancelDownload()
    fun installUpdate()
}

private fun attributions(): List<AttributionUi> =
    ForecastSource.entries.map { AttributionUi(it.displayName, it.attribution, it.attributionUrl) }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val updater: AppUpdater,
) : ViewModel(), SettingsActions {

    private val update = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val updateState: StateFlow<UpdateUi> = update.asStateFlow()
    private var downloadJob: Job? = null
    private var downloadedApk: File? = null

    val uiState: StateFlow<SettingsUiState> = settings.preferences
        .map { SettingsUiState(preferences = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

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
