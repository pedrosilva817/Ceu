package pt.ceu.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaMapper
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherCondition

/** Real IPMA forecast for Póvoa de Varzim (1131300), run of 18 Dec 2026. */
class IpmaMapperTest {

    private val zone = ZoneId.of("Europe/Lisbon")
    private val now = Instant.parse("2026-12-18T20:10:00Z")
    private val entries = TestResources.json.decodeFromString(ListSerializer(IpmaEntry.serializer()), TestResources.read("ipma_aggregate.json"))
    private val f = IpmaMapper().map(entries, 41.38, -8.76, zone, now)

    @Test
    fun `hourly starts at the current hour and goes 3-hourly after day 3`() {
        assertEquals(ForecastSource.IPMA, f.source)
        assertEquals(Instant.parse("2026-12-18T20:00:00Z"), f.hourly.first().time)
        assertEquals(15.0, f.current.temperatureC, 1e-9)
        val late = f.hourly.last()
        assertEquals(3, late.stepHours)
        assertEquals(Instant.parse("2026-12-24T00:00:00Z"), late.time)
    }

    @Test
    fun `symbols follow IPMA's type and intensity`() {
        fun at(iso: String) = f.hourly.first { it.time == Instant.parse(iso) }.condition
        assertEquals(WeatherCondition.LIGHT_RAIN, at("2026-12-18T20:00:00Z")) // type 10
        assertEquals(WeatherCondition.RAIN, at("2026-12-18T22:00:00Z")) // type 9, moderate
        assertEquals(WeatherCondition.THUNDERSTORM, at("2026-12-19T20:00:00Z")) // type 20
        assertEquals(WeatherCondition.PARTLY_CLOUDY, at("2026-12-20T13:00:00Z")) // type 3
        assertEquals(WeatherCondition.HEAVY_RAIN, IpmaMapper.condition(6, 3))
        assertEquals(WeatherCondition.HEAVY_RAIN, IpmaMapper.condition(11))
        assertEquals(WeatherCondition.DRIZZLE, IpmaMapper.condition(15))
    }

    @Test
    fun `hours without a chance take the 3-hour value that covers them`() {
        fun pop(iso: String) = f.hourly.first { it.time == Instant.parse(iso) }.precipitationProbability
        assertEquals(100, pop("2026-12-18T20:00:00Z")) // from 21:00
        assertEquals(100, pop("2026-12-18T21:00:00Z"))
        assertEquals(100, pop("2026-12-18T22:00:00Z")) // from 00:00
    }

    @Test
    fun `days summarise 07h to midnight with the most frequent condition`() {
        assertEquals(LocalDate.of(2026, 12, 18), f.daily.first().date)
        assertEquals(10, f.daily.size)
        val today = f.daily.first()
        // 18 Dec: light rain most of the waking hours (IPMA type 10), not the moderate rain at 22–23 h.
        assertEquals(WeatherCondition.LIGHT_RAIN, today.condition)
        assertEquals(12.4, today.minC, 1e-9)
        assertEquals(16.0, today.maxC, 1e-9)
        // 20 Dec: light rain only until 09:00, then partly cloudy.
        val sunday = f.daily.first { it.date == LocalDate.of(2026, 12, 20) }
        assertEquals(WeatherCondition.LIGHT_RAIN, sunday.condition)
        // Days without hourly data keep IPMA's daily value.
        val last = f.daily.last()
        assertEquals(WeatherCondition.MOSTLY_CLEAR, last.condition)
        assertEquals(10, last.precipitationProbability)
        assertTrue(last.sunrise != null)
        assertNull(today.precipitationSumMm)
    }
}
