package pt.ceu.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.openmeteo.OpenMeteoMapper
import pt.ceu.app.data.remote.openmeteo.OpenMeteoResponse
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherCondition

class OpenMeteoMapperTest {

    private val mapper = OpenMeteoMapper()
    private val now = Instant.parse("2026-11-20T10:20:00Z")

    private fun response(file: String) =
        TestResources.json.decodeFromString(OpenMeteoResponse.serializer(), TestResources.read(file))

    @Test
    fun `maps a single-model response`() {
        val f = mapper.map(response("openmeteo_single.json"), "best_match", now)

        assertEquals(ForecastSource.OPEN_METEO, f.source)
        assertEquals(ZoneId.of("Europe/Lisbon"), f.timeZone)

        // Current
        assertEquals(15.2, f.current.temperatureC, 0.001)
        assertEquals(14.1, f.current.apparentTemperatureC!!, 0.001)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, f.current.condition)
        assertEquals(72, f.current.relativeHumidity)
        assertEquals(1018.4, f.current.pressureHpa!!, 0.001)
        assertEquals(27.0, f.current.windGustKmh!!, 0.001)
        // Fields missing from the "current" block come from the current hour
        assertEquals(10.0, f.current.dewPointC!!, 0.001)
        assertEquals(24.14, f.current.visibilityKm!!, 0.001)
        assertEquals(1.5, f.current.uvIndex!!, 0.001)

        // Hourly
        assertEquals(3, f.hourly.size)
        assertEquals(Instant.parse("2026-11-20T10:00:00Z"), f.hourly.first().time)
        assertEquals(WeatherCondition.LIGHT_RAIN, f.hourly[2].condition)
        assertEquals(40, f.hourly[2].precipitationProbability)
        assertEquals(9.0, f.hourly[2].visibilityKm!!, 0.001)

        // Daily
        assertEquals(2, f.daily.size)
        val today = f.daily.first()
        assertEquals(LocalDate.of(2026, 11, 20), today.date)
        assertEquals(18.2, today.maxC, 0.001)
        assertEquals(11.4, today.minC, 0.001)
        assertEquals(WeatherCondition.LIGHT_RAIN, today.condition) // WMO 61 = slight rain
        assertEquals(70, today.precipitationProbability)
        assertEquals(Instant.ofEpochSecond(1795160100), today.sunrise)
    }

    @Test
    fun `filters out hours before the current hour`() {
        val later = Instant.parse("2026-11-20T11:05:00Z")
        val f = mapper.map(response("openmeteo_single.json"), "best_match", later)
        assertEquals(2, f.hourly.size)
        assertEquals(Instant.parse("2026-11-20T11:00:00Z"), f.hourly.first().time)
    }

    @Test
    fun `forecast survives a round trip through the cache`() {
        val f = mapper.map(response("openmeteo_single.json"), "best_match", now)
        val encoded = TestResources.json.encodeToString(Forecast.serializer(), f)
        val decoded = TestResources.json.decodeFromString(Forecast.serializer(), encoded)
        assertEquals(f, decoded)
        assertTrue(encoded.contains("Europe/Lisbon"))
    }
}
