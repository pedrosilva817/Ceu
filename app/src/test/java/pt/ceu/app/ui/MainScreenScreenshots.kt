package pt.ceu.app.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaMapper
import pt.ceu.app.domain.model.AirQuality
import pt.ceu.app.domain.model.AqiHour
import pt.ceu.app.domain.model.Pollen
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.components.CloudTextures
import pt.ceu.app.ui.main.ForecastUiMapper
import pt.ceu.app.ui.main.LocationPageUi
import pt.ceu.app.ui.main.MainContent
import pt.ceu.app.ui.main.MainUiState
import pt.ceu.app.ui.theme.CeuTheme

/**
 * Pictures of the main screen with the real IPMA forecast for Póvoa de Varzim, written to
 * app/build/outputs/roborazzi. Only run with -Pscreenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34])
class MainScreenScreenshots {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun onlyOnRequest() {
        assumeTrue(System.getProperty("ceu.screenshots") == "true")
        // Clouds are normally made in the background; make them first so the picture has them.
        SkyKind.entries.forEach { CloudTextures.get(it) }
    }

    private fun state(): MainUiState {
        val zone = ZoneId.of("Europe/Lisbon")
        val now = Instant.parse("2026-12-18T11:20:00Z")
        val entries = TestResources.json.decodeFromString(ListSerializer(IpmaEntry.serializer()), TestResources.read("ipma_aggregate.json"))
        val air = AirQuality(
            time = now,
            europeanAqi = 32,
            pm25 = 5.3,
            pm10 = 13.2,
            hourly = (0 until 24).map { AqiHour(now.plusSeconds(3600L * it), listOf(28, 30, 32, 34, 36, 31, 27, 24)[it % 8]) },
            pollen = Pollen(trees = 0.0, grasses = 3.0, weeds = 0.0),
        )
        val ipma = IpmaMapper().map(entries, 41.38, -8.76, zone, now)
        // What Open-Meteo adds to IPMA's days: amounts and gusts.
        val mm = listOf(6.4, 9.8, 3.1, 1.2, 0.3, 0.0, 0.0, 0.1, 0.7, 2.4)
        val gust = listOf(48.0, 62.0, 51.0, 37.0, 30.0, 18.0, 16.0, 22.0, 27.0, 33.0)
        val forecast = ipma.copy(
            airQuality = air,
            daily = ipma.daily.mapIndexed { i, d -> d.copy(precipitationSumMm = mm[i % mm.size], windGustMaxKmh = gust[i % gust.size]) },
        )
        val location = SavedLocation(1, "Póvoa de Varzim", "Porto", "Portugal", 41.38, -8.76, zone, false, 0)
        val ui = ForecastUiMapper(UnitFormatter(), now).map(location, forecast, "Previsão do IPMA")
        return MainUiState(
            isLoading = false,
            pages = listOf(LocationPageUi(1, location.name, false, ui, isRefreshing = false, error = null)),
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phone() {
        rule.setContent { CeuTheme { MainContent(state = state()) } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/main_phone.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h3000dp-xxhdpi")
    fun wholePage() {
        rule.setContent { CeuTheme { MainContent(state = state()) } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/main_whole_page.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun dailyCards() {
        val now = Instant.parse("2026-12-18T11:20:00Z")
        val om = pt.ceu.app.data.remote.openmeteo.OpenMeteoMapper().map(
            TestResources.json.decodeFromString(pt.ceu.app.data.remote.openmeteo.OpenMeteoResponse.serializer(), TestResources.read("openmeteo_single.json")),
            "ecmwf_ifs025", now,
        )
        val location = SavedLocation(1, "Póvoa de Varzim", "Porto", "Portugal", 41.38, -8.76, om.timeZone, false, 0)
        val omRows = ForecastUiMapper(UnitFormatter(), now).map(location, om, "ECMWF").daily
        val ipmaRows = state().pages.first().forecast!!.daily
        rule.setContent {
            CeuTheme {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.background(androidx.compose.ui.graphics.Color.Black)) {
                    pt.ceu.app.ui.main.DailyCard(ipmaRows, onDayClick = {})
                    pt.ceu.app.ui.main.DailyCard(omRows, onDayClick = {})
                }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/daily_cards.png")
    }
}
