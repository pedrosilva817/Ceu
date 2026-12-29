package pt.ceu.app.ui

import android.app.Application
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pt.ceu.app.data.prefs.ZoomStore
import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.ui.main.WarningGroupUi
import pt.ceu.app.ui.main.WarningIcons
import pt.ceu.app.ui.main.WarningUi
import pt.ceu.app.ui.settings.SettingsActions
import pt.ceu.app.ui.settings.SettingsContent
import pt.ceu.app.ui.settings.SettingsUiState
import pt.ceu.app.ui.settings.UpdateUi
import pt.ceu.app.ui.theme.CeuTheme
import pt.ceu.app.ui.theme.Zoomed

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ZoomTest {

    @get:Rule
    val rule = createComposeRule()

    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Before
    @After
    fun normal() = ZoomStore.reset(context)

    private object NoActions : SettingsActions {
        override fun setRainAlertsEnabled(enabled: Boolean) = Unit
        override fun checkForUpdates() = Unit
        override fun downloadUpdate() = Unit
        override fun cancelDownload() = Unit
        override fun installUpdate() = Unit
    }

    @Test
    fun `the buttons change the zoom, stop at the limit and the choice is kept`() {
        rule.setContent { CeuTheme { SettingsContent(SettingsUiState(), UpdateUi.Idle, NoActions, onBack = {}) } }
        rule.onNodeWithContentDescription("Aumentar").performClick()
        rule.onNodeWithText("110%").assertExists()
        rule.onNodeWithText("Voltar ao normal").performClick()
        rule.onNodeWithText("100%").assertExists()
        repeat(4) { rule.onNodeWithContentDescription("Diminuir").performClick() }
        rule.onNodeWithText("60%").assertExists()
        rule.onNodeWithContentDescription("Diminuir").assertIsNotEnabled()
        ZoomStore.init(context) // as when the app opens again
        assertEquals(60, ZoomStore.percent)
    }

    @Test
    fun `a tap on the warning triangle shows every warning of that colour`() {
        fun w(what: String) = WarningUi(WarningLevel.YELLOW, what, "Aviso amarelo de $what", "Até amanhã às 06:00", "Texto de $what")
        val group = WarningGroupUi(WarningLevel.YELLOW, "Aviso amarelo de chuva e vento", listOf(w("chuva"), w("vento")))
        rule.setContent { CeuTheme { WarningIcons(listOf(group)) } }
        rule.onNodeWithText("Texto de chuva").assertDoesNotExist()
        rule.onNodeWithContentDescription("Aviso amarelo de chuva e vento").performClick()
        listOf("Aviso amarelo de chuva e vento", "Chuva", "Texto de chuva", "Vento", "Texto de vento").forEach { rule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `the page and its dialogs scale once`() {
        repeat(2) { ZoomStore.increase(context) }
        var phone = 0f
        var page = 0f
        var nested = 0f
        var dialog = 0f
        rule.setContent {
            phone = LocalDensity.current.density
            CeuTheme {
                page = LocalDensity.current.density
                Zoomed { nested = LocalDensity.current.density }
                AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Zoomed { dialog = LocalDensity.current.density } })
            }
        }
        rule.waitForIdle()
        assertEquals(phone * 1.2f, page, 0.01f)
        assertEquals(page, nested, 0.01f)
        assertEquals(page, dialog, 0.01f)
    }
}
