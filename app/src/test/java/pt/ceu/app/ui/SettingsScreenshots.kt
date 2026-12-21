package pt.ceu.app.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.components.CloudTextures
import pt.ceu.app.ui.settings.SettingsActions
import pt.ceu.app.ui.settings.SettingsContent
import pt.ceu.app.ui.settings.SettingsUiState
import pt.ceu.app.ui.settings.UpdateUi
import pt.ceu.app.ui.theme.CeuTheme

/** Pictures of the settings pages, written to app/build/outputs/roborazzi. Only run with -Pscreenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenshots {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun onlyOnRequest() {
        assumeTrue(System.getProperty("ceu.screenshots") == "true")
        SkyKind.entries.forEach { CloudTextures.get(it) }
    }

    private object NoActions : SettingsActions {
        override fun setRainAlertsEnabled(enabled: Boolean) = Unit
        override fun checkForUpdates() = Unit
        override fun downloadUpdate() = Unit
        override fun cancelDownload() = Unit
        override fun installUpdate() = Unit
    }

    private fun shoot(state: SettingsUiState, name: String) {
        rule.setContent { CeuTheme { SettingsContent(state, UpdateUi.UpToDate, NoActions, onBack = {}) } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_$name.png")
    }

    @Test fun main() = shoot(SettingsUiState(), "main")

    @Test
    @Config(qualifiers = "w411dp-h1600dp-xxhdpi")
    fun alertsOn() = shoot(SettingsUiState(preferences = UserPreferences(rainAlertsEnabled = true)), "alerts_on")
}
