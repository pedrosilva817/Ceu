package pt.ceu.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.ceu.app.ui.main.ErrorUi
import pt.ceu.app.ui.main.LocationPageUi
import pt.ceu.app.ui.main.MainContent
import pt.ceu.app.ui.main.MainUiState
import pt.ceu.app.ui.theme.CeuTheme

/** A failed refresh with no cached data shows the message and a working retry button. */
@RunWith(AndroidJUnit4::class)
class MainScreenTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun errorWithoutDataOffersRetry() {
        var retried: Long? = null
        val state = MainUiState(
            isLoading = false,
            pages = listOf(
                LocationPageUi(
                    locationId = 7,
                    name = "Póvoa de Varzim",
                    isDeviceLocation = false,
                    forecast = null,
                    isRefreshing = false,
                    error = ErrorUi("Sem ligação à internet.", canRetry = true),
                ),
            ),
        )

        rule.setContent { CeuTheme { MainContent(state = state, onRefresh = { retried = it }) } }

        rule.onNodeWithText("Sem ligação à internet.").assertIsDisplayed()
        rule.onNodeWithText("Tentar novamente").performClick()
        rule.waitForIdle()

        assertEquals(7L, retried)
    }

    @Test
    fun menuOffersAddPlace() {
        var added = false
        val state = MainUiState(
            isLoading = false,
            pages = listOf(LocationPageUi(1, "Porto", false, forecast = null, isRefreshing = true, error = null)),
        )

        rule.setContent { CeuTheme { MainContent(state = state, onAddLocation = { added = true }) } }

        rule.onNodeWithTag("main_menu").performClick()
        rule.onNodeWithText("Adicionar local").performClick()
        rule.waitForIdle()

        assertEquals(true, added)
    }
}
