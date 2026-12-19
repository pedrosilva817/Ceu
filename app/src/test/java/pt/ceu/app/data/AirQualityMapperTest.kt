package pt.ceu.app.data

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.ceu.app.data.remote.openmeteo.AirQualityMapper
import pt.ceu.app.data.remote.openmeteo.AirQualityResponse
import pt.ceu.app.domain.util.MoonPhase

class AirQualityMapperTest {

    private val now = Instant.parse("2026-12-18T11:20:00Z")
    private val t0 = Instant.parse("2026-12-18T00:00:00Z").epochSecond

    @Test
    fun `keeps the next 24 hours and the highest pollen by group`() {
        val hours = (0 until 48).map { t0 + it * 3600L }
        val response = AirQualityResponse(
            current = AirQualityResponse.Current(now.epochSecond, 32.4, 5.3, 13.2),
            hourly = AirQualityResponse.Hourly(
                time = hours,
                europeanAqi = hours.indices.map { it.toDouble() },
                alder = hours.indices.map { if (it == 20) 12.0 else 0.0 },
                olive = hours.indices.map { if (it == 47) 99.0 else 1.0 }, // beyond 24 h: ignored
                grass = hours.indices.map { null },
            ),
        )
        val a = AirQualityMapper.map(response, now)!!
        assertEquals(32, a.europeanAqi)
        assertEquals(24, a.hourly.size)
        assertEquals(11, a.hourly.first().aqi) // the hour 11:00–12:00 is still current
        assertEquals(12.0, a.pollen!!.trees, 0.0)
        assertEquals(0.0, a.pollen!!.grasses, 0.0)
    }

    @Test
    fun `no current index means no air quality`() {
        assertNull(AirQualityMapper.map(AirQualityResponse(current = AirQualityResponse.Current(0, null)), now))
    }

    @Test
    fun `moon phase matches known dates`() {
        // Full moon on 24 Dec 2026 ~01:28 UTC, new moon on 9 Dec 2026 ~00:52 UTC.
        assertEquals(0.5, MoonPhase.cycle(Instant.parse("2026-12-24T01:28:00Z")), 0.03)
        assertEquals(0.0, MoonPhase.cycle(Instant.parse("2026-12-09T00:52:00Z")).let { if (it > 0.5) it - 1 else it }, 0.03)
        val next = MoonPhase.next(0.5, now)
        assertEquals(true, next.isAfter(Instant.parse("2026-12-23T12:00:00Z")) && next.isBefore(Instant.parse("2026-12-24T14:00:00Z")))
    }
}
