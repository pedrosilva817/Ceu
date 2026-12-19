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
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.components.CloudTextures
import pt.ceu.app.ui.settings.ModelPreview
import pt.ceu.app.ui.settings.SettingsActions
import pt.ceu.app.ui.settings.SettingsContent
import pt.ceu.app.ui.settings.SettingsPage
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
        override fun updatePreferences(transform: (UserPreferences) -> UserPreferences) = Unit
        override fun setTheme(theme: ThemePreference) = Unit
        override fun setRainAlertsEnabled(enabled: Boolean) = Unit
        override fun loadModelPreviews() = Unit
        override fun checkForUpdates() = Unit
        override fun downloadUpdate() = Unit
        override fun cancelDownload() = Unit
        override fun installUpdate() = Unit
    }

    private val state = SettingsUiState(
        previewPlace = "Póvoa de Varzim",
        previews = mapOf(
            "ipma" to ModelPreview("13°", "Aguaceiros fracos"),
            "best_match" to ModelPreview("12°", "Chuvisco"),
            "ecmwf_ifs025" to ModelPreview("12°", "Chuva fraca"),
            "icon_seamless" to ModelPreview("11°", "Aguaceiros fracos"),
            "meteofrance_seamless" to ModelPreview("12°", "Nublado"),
            "ukmo_seamless" to ModelPreview("13°", "Chuva fraca"),
            "gfs_seamless" to ModelPreview("12°", "Chuvisco"),
        ),
    )

    private fun shoot(page: SettingsPage, name: String) {
        rule.setContent { CeuTheme { SettingsContent(page, state, UpdateUi.Idle, NoActions, onOpen = {}, onBack = {}) } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_$name.png")
    }

    @Test fun main() = shoot(SettingsPage.MAIN, "main")
    @Test fun units() = shoot(SettingsPage.UNITS, "units")
    @Test fun source() = shoot(SettingsPage.SOURCE, "source")
    @Test fun icons() = shoot(SettingsPage.ICONS, "icons")
    @Test fun sections() = shoot(SettingsPage.SECTIONS, "sections")
    @Test fun sky() = shoot(SettingsPage.SKY, "sky")
    @Test fun troubleshooting() = shoot(SettingsPage.TROUBLESHOOTING, "troubleshooting")
    @Test fun privacy() = shoot(SettingsPage.PRIVACY, "privacy")
    @Test fun providers() = shoot(SettingsPage.PROVIDERS, "providers")
    @Test fun about() = shoot(SettingsPage.ABOUT, "about")
}
