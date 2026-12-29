package pt.ceu.app.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.builtins.ListSerializer
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import pt.ceu.app.data.prefs.ZoomStore
import pt.ceu.app.ui.main.WarningDetails
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaMapper
import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.domain.model.WeatherWarning
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.SkyUi
import pt.ceu.app.ui.common.skyKindOf
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.locations.LocationCardUi
import pt.ceu.app.ui.locations.LocationsUiState
import pt.ceu.app.ui.locations.PlacesSheetContent
import pt.ceu.app.ui.main.DayDetail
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
    }

    private val now = Instant.parse("2026-12-18T11:20:00Z")

    private fun state(warnings: List<WeatherWarning>? = null): MainUiState {
        val zone = ZoneId.of("Europe/Lisbon")
        val entries = TestResources.json.decodeFromString(ListSerializer(IpmaEntry.serializer()), TestResources.read("ipma_aggregate.json"))
        val forecast = IpmaMapper().map(entries, 41.38, -8.76, zone, now).copy(
            warnings = warnings ?: listOf(
                WeatherWarning(
                    WarningLevel.YELLOW, "Precipitação", Instant.parse("2026-12-18T09:00:00Z"), Instant.parse("2026-12-19T06:00:00Z"),
                    "Períodos de chuva por vezes forte.",
                ),
            ),
        )
        val location = SavedLocation(1, "Póvoa de Varzim", "Porto", "Portugal", 41.38, -8.76, zone, false, 0)
        val ui = ForecastUiMapper(UnitFormatter(), now).map(location, forecast, "Previsão do IPMA")
        val other = SavedLocation(2, "Lisboa", "Lisboa", "Portugal", 38.72, -9.14, zone, false, 1)
        return MainUiState(
            isLoading = false,
            pages = listOf(
                LocationPageUi(1, location.name, false, ui, isRefreshing = false, error = null),
                LocationPageUi(2, other.name, false, ui, isRefreshing = false, error = null),
            ),
        )
    }

    private fun shoot(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                CeuTheme { content() }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phone() = shoot("main_phone") { MainContent(state = state()) }

    private fun setZoom(percent: Int) {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("ceu_zoom", 0).edit().putInt("percent", percent).commit()
        ZoomStore.init(context)
    }

    @After
    fun normalZoom() = setZoom(100)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun zoomSmallest() { setZoom(60); shoot("zoom_60") { MainContent(state = severalWarnings()) } }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun zoomNormal() = shoot("zoom_100") { MainContent(state = severalWarnings()) }

    /** The smallest phones with the biggest zoom. */
    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun zoomBiggest() { setZoom(140); shoot("zoom_140") { MainContent(state = severalWarnings()) } }

    @Test
    @Config(qualifiers = "w330dp-h500dp-xxhdpi")
    fun warningDetails() = shoot("warning_details") {
        Box(Modifier.background(Color(0xFF16224A))) { WarningDetails(severalWarnings().pages.first().forecast!!.warnings.last()) }
    }

    private fun severalWarnings(): MainUiState {
        fun w(level: WarningLevel, type: String, text: String) =
            WeatherWarning(level, type, Instant.parse("2026-12-18T09:00:00Z"), Instant.parse("2026-12-19T06:00:00Z"), text)
        return state(
            listOf(
                w(WarningLevel.ORANGE, "Agitação Marítima", "Ondas de noroeste com 5 a 6 metros."),
                w(WarningLevel.YELLOW, "Precipitação", "Períodos de chuva por vezes forte."),
                w(WarningLevel.YELLOW, "Vento", "Rajadas até 80 km/h."),
            ),
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h3200dp-xxhdpi")
    fun wholePage() = shoot("main_whole_page") { MainContent(state = state()) }

    /** Grandparents' phones often have the biggest text size on. */
    @Test
    @Config(qualifiers = "w360dp-h4200dp-xxhdpi")
    fun largeText() = shoot("main_large_text", fontScale = 1.5f) { MainContent(state = state()) }

    @Test
    @Config(qualifiers = "w411dp-h2000dp-xxhdpi")
    fun dayDetail() = shoot("day_detail") {
        Box(Modifier.background(Color(0xFF1B2030))) { DayDetail(state().pages.first().forecast!!.days[1].detail) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun places() = shoot("places_sheet") {
        Box(Modifier.background(Color(0xFF161A22))) {
            PlacesSheetContent(
                state = LocationsUiState(
                    isLoading = false,
                    locations = listOf(
                        LocationCardUi(0, "Póvoa de Varzim", "Onde estou", null, "Aguaceiros", "13°", null, SkyKind.RAIN, true, ""),
                        LocationCardUi(1, "Braga", "", null, "Céu nublado", "11°", null, SkyKind.CLOUDY_DAY, false, ""),
                        LocationCardUi(2, "Lisboa", "", null, "Céu limpo", "16°", null, SkyKind.CLEAR_DAY, false, ""),
                    ),
                ),
                currentLocationId = 1,
            )
        }
    }

    /** The main screen with the weather on screen set to [condition], to see the page colour. */
    private fun shootSky(name: String, condition: WeatherCondition, isDay: Boolean) {
        val base = state()
        val pages = base.pages.map { page ->
            val f = page.forecast!!
            page.copy(
                forecast = f.copy(
                    sky = SkyUi(skyKindOf(condition, isDay), condition, isDay),
                    header = f.header.copy(condition = condition, isDay = isDay, conditionLabel = condition.label),
                    warnings = emptyList(),
                ),
            )
        }
        shoot(name) { MainContent(state = base.copy(pages = pages)) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_clear_day() = shootSky("sky_clear_day", WeatherCondition.CLEAR, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_clear_night() = shootSky("sky_clear_night", WeatherCondition.CLEAR, isDay = false)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_partly_day() = shootSky("sky_partly_day", WeatherCondition.PARTLY_CLOUDY, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_partly_night() = shootSky("sky_partly_night", WeatherCondition.PARTLY_CLOUDY, isDay = false)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_cloudy_day() = shootSky("sky_cloudy_day", WeatherCondition.CLOUDY, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_cloudy_night() = shootSky("sky_cloudy_night", WeatherCondition.CLOUDY, isDay = false)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_rain() = shootSky("sky_rain", WeatherCondition.RAIN, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_thunder() = shootSky("sky_thunder", WeatherCondition.THUNDERSTORM, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_snow() = shootSky("sky_snow", WeatherCondition.SNOW, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun sky_fog() = shootSky("sky_fog", WeatherCondition.FOG, isDay = true)

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun empty() = shoot("main_empty") { MainContent(state = MainUiState(isLoading = false)) }
}
