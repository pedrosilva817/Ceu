package pt.ceu.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaOverlay
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.IPMA_MODEL_ID
import pt.ceu.app.domain.model.WeatherCondition

class IpmaOverlayTest {

    private val zone = ZoneId.of("Europe/Lisbon")
    private val now = Instant.parse("2026-12-18T20:10:00Z")

    private fun hour(iso: String) = HourlyForecast(
        time = Instant.parse(iso), temperatureC = 10.0, condition = WeatherCondition.CLOUDY, isDay = false,
        precipitationProbability = 20, precipitationMm = 0.4, pressureHpa = 1012.0, windSpeedKmh = 30.0,
    )

    private val blend = Forecast(
        41.38, -8.76, ForecastSource.OPEN_METEO, "blend", zone, now,
        CurrentConditions(Instant.parse("2026-12-18T20:00:00Z"), 10.0, WeatherCondition.CLOUDY, false, pressureHpa = 1012.0),
        hourly = listOf(hour("2026-12-18T20:00:00Z"), hour("2026-12-18T21:00:00Z"), hour("2026-12-25T05:00:00Z")),
        daily = listOf(
            DailyForecast(LocalDate.of(2026, 12, 18), 9.0, 14.0, WeatherCondition.CLOUDY, precipitationProbability = 20),
            DailyForecast(LocalDate.of(2026, 12, 30), 7.0, 12.0, WeatherCondition.CLEAR, precipitationProbability = 0),
        ),
    )

    private val entries = listOf(
        IpmaEntry(1, "2026-12-18T20:00:00", tempMean = "14.3", humidity = "93.1", windSpeed = "15.5", windDirection = "NW",
            precipitationProbability = "80.0", weatherTypeId = 9, precipitationIntensity = 2, utci = "12.7"),
        IpmaEntry(1, "2026-12-18T21:00:00", tempMean = "14.0", precipitationProbability = "-99.0", weatherTypeId = 3),
        IpmaEntry(24, "2026-12-18T00:00:00", tempMin = "12.4", tempMax = "16.0", precipitationProbability = "100.0",
            weatherTypeId = 10, precipitationIntensity = 1, uvIndex = "0.6"),
    )

    private val f = IpmaOverlay.apply(blend, entries, zone)

    @Test
    fun `IPMA values replace the blend where IPMA has them`() {
        assertEquals(IPMA_MODEL_ID, f.modelId)
        val h = f.hourly[0]
        assertEquals(14.3, h.temperatureC, 1e-9)
        assertEquals(WeatherCondition.RAIN, h.condition) // type 9 with moderate intensity
        assertEquals(80, h.precipitationProbability)
        assertEquals(15.5, h.windSpeedKmh!!, 1e-9)
        assertEquals(315.0, h.windDirectionDeg!!, 1e-9)
        assertEquals(12.7, h.apparentTemperatureC!!, 1e-9)
        assertEquals(1012.0, h.pressureHpa!!, 1e-9) // IPMA has no pressure: the blend's stays
        assertEquals(14.3, f.current.temperatureC, 1e-9)
    }

    @Test
    fun `no data and dry hours keep the blend's chance and drop its mm`() {
        val h = f.hourly[1]
        assertEquals(WeatherCondition.PARTLY_CLOUDY, h.condition)
        assertEquals(20, h.precipitationProbability) // "-99" → blend
        assertEquals(0.0, h.precipitationMm!!, 1e-9) // IPMA says dry
    }

    @Test
    fun `days IPMA covers use IPMA, the rest the blend`() {
        val today = f.daily[0]
        assertEquals(12.4, today.minC, 1e-9)
        assertEquals(16.0, today.maxC, 1e-9)
        assertEquals(WeatherCondition.LIGHT_RAIN, today.condition) // 10 = "chuva fraca ou chuvisco"
        assertEquals(100, today.precipitationProbability)
        assertEquals(WeatherCondition.CLEAR, f.daily[1].condition)
        assertEquals(10.0, f.hourly[2].temperatureC, 1e-9) // beyond IPMA's hours
    }
}
