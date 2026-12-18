package pt.ceu.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaMapper
import pt.ceu.app.data.remote.ipma.IpmaProvider
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherCondition

class IpmaMapperTest {

    private val now = Instant.parse("2026-11-20T14:20:00Z")
    private val lisbon = ZoneId.of("Europe/Lisbon")

    private fun forecast() = IpmaMapper().map(
        entries = TestResources.json.decodeFromString(ListSerializer(IpmaEntry.serializer()), TestResources.read("ipma_aggregate.json")),
        latitude = 38.72,
        longitude = -9.14,
        zone = lisbon,
        now = now,
    )

    @Test
    fun `merges hourly and 3-hourly data, without -99 values`() {
        val f = forecast()
        assertEquals(ForecastSource.IPMA, f.source)
        assertEquals(3, f.hourly.size)
        assertEquals(Instant.parse("2026-11-20T14:00:00Z"), f.hourly[0].time)
        assertEquals(16.0, f.hourly[0].temperatureC, 1e-9)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, f.hourly[0].condition)
        assertEquals(20, f.hourly[0].precipitationProbability)
        assertEquals(315.0, f.hourly[0].windDirectionDeg!!, 1e-9)
        assertEquals(12.0, f.hourly[0].windSpeedKmh!!, 1e-9)
        assertNull(f.hourly[1].precipitationProbability) // "-99.0" = no data
        assertEquals(WeatherCondition.RAIN, f.hourly[1].condition)
        assertEquals(Instant.parse("2026-11-21T03:00:00Z"), f.hourly[2].time)
    }

    @Test
    fun `current comes from the nearest hour, with UTCI feels-like`() {
        val c = forecast().current
        assertEquals(16.0, c.temperatureC, 1e-9)
        assertEquals(15.1, c.apparentTemperatureC!!, 1e-9)
        assertEquals(70, c.relativeHumidity)
        assertNotNull(c.dewPointC)
    }

    @Test
    fun `daily with lows, highs, UV and calculated sun times`() {
        val days = forecast().daily
        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 11, 20), days[0].date)
        assertEquals(12.9, days[0].minC, 1e-9)
        assertEquals(17.5, days[0].maxC, 1e-9)
        assertEquals(1.9, days[0].uvIndexMax!!, 1e-9)
        assertEquals(33, days[0].precipitationProbability)
        assertEquals(18.0, days[0].windSpeedMaxKmh!!, 1e-9)
        assertNotNull(days[0].sunrise)
        assertEquals(WeatherCondition.CLEAR, days[1].condition)
    }

    @Test
    fun `IPMA weather types`() {
        assertEquals(WeatherCondition.THUNDERSTORM, IpmaMapper.condition(23))
        assertEquals(WeatherCondition.FOG, IpmaMapper.condition(17))
        assertEquals(WeatherCondition.DRIZZLE, IpmaMapper.condition(15))
        assertEquals(WeatherCondition.CLOUDY, IpmaMapper.condition(-99))
    }

    @Test
    fun `distance between Lisbon and Porto`() {
        val km = IpmaProvider.distanceKm(38.7660, -9.1286, 41.1580, -8.6294)
        assertTrue("obtido $km", km in 260.0..290.0)
    }
}
