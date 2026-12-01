package pt.ceu.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.ui.common.fullLabel
import pt.ceu.app.ui.main.LocationPageUi
import pt.ceu.app.ui.main.MainContent
import pt.ceu.app.ui.main.MainUiState
import pt.ceu.app.ui.main.SourceOptionUi
import pt.ceu.app.ui.theme.CeuTheme

/** Troca de fonte/modelo no seletor do ecrã principal. */
@RunWith(AndroidJUnit4::class)
class SourceSwitchTest {

    @get:Rule
    val rule = createComposeRule()

    private val best = WeatherModel(ForecastSource.OPEN_METEO, "blend", "Combinado")
    private val ipma = WeatherModel(ForecastSource.IPMA, "ipma", "IPMA")
    private val windyGfs = WeatherModel(ForecastSource.WINDY, "gfs", "GFS")

    private fun state(active: WeatherModel, windyEnabled: Boolean) = MainUiState(
        isLoading = false,
        pages = listOf(LocationPageUi(1, "Lisboa", false, forecast = null, isRefreshing = true, error = null)),
        activeModel = active,
        activeModelLabel = active.fullLabel,
        sources = listOf(
            SourceOptionUi(ForecastSource.OPEN_METEO, "Open-Meteo", listOf(best), enabled = true, hint = null),
            SourceOptionUi(ForecastSource.IPMA, "IPMA", listOf(ipma), enabled = true, hint = null),
            SourceOptionUi(
                ForecastSource.WINDY,
                "Windy",
                listOf(windyGfs),
                enabled = windyEnabled,
                hint = if (windyEnabled) null else "Requer chave de API (Definições)",
            ),
        ),
    )

    @Test
    fun escolherOutroModeloAtualizaOSeletor() {
        var uiState by mutableStateOf(state(best, windyEnabled = false))
        var selected: WeatherModel? = null

        rule.setContent {
            CeuTheme {
                MainContent(
                    state = uiState,
                    onSelectModel = {
                        selected = it
                        uiState = state(it, windyEnabled = false)
                    },
                )
            }
        }

        rule.onNodeWithText("Open-Meteo Combinado").assertIsDisplayed()
        rule.onNodeWithTag("source_chip").performClick()

        // A Windy sem chave aparece mas não pode ser escolhida.
        rule.onNodeWithTag("model_WINDY_gfs").assertIsNotEnabled()

        rule.onNodeWithTag("model_IPMA_ipma").performClick()
        rule.waitForIdle()

        assertEquals(ipma, selected)
        rule.onNodeWithText("IPMA").assertIsDisplayed()
    }

    @Test
    fun windyComChavePodeSerEscolhida() {
        var uiState by mutableStateOf(state(best, windyEnabled = true))
        var selected: WeatherModel? = null

        rule.setContent {
            CeuTheme {
                MainContent(
                    state = uiState,
                    onSelectModel = {
                        selected = it
                        uiState = state(it, windyEnabled = true)
                    },
                )
            }
        }

        rule.onNodeWithTag("source_chip").performClick()
        rule.onNodeWithTag("model_WINDY_gfs").performClick()
        rule.waitForIdle()

        assertEquals(windyGfs, selected)
        rule.onNodeWithText("Windy GFS").assertIsDisplayed()
    }
}
