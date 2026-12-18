package pt.ceu.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.domain.util.SunCalculator
import pt.ceu.app.domain.util.Units

class UnitsTest {

    @Test
    fun `basic conversions`() {
        assertEquals(0.0, Units.kelvinToCelsius(273.15), 1e-9)
        assertEquals(36.0, Units.msToKmh(10.0), 1e-9)
        assertEquals(5.0, Units.metersToMm(0.005), 1e-9)
        assertEquals(1013.25, Units.paToHpa(101325.0), 1e-9)
        assertEquals(212.0, Units.celsiusToFahrenheit(100.0), 1e-9)
        assertEquals(10.0, Units.kmhToMs(36.0), 1e-9)
    }

    @Test
    fun `Windy units`() {
        assertEquals(20.0, Units.fromWindyUnit(293.15, "K"), 1e-9)
        assertEquals(18.0, Units.fromWindyUnit(5.0, "m*s-1"), 1e-9)
        assertEquals(2.0, Units.fromWindyUnit(0.002, "m"), 1e-9)
        assertEquals(1000.0, Units.fromWindyUnit(100000.0, "Pa"), 1e-9)
        assertEquals(55.0, Units.fromWindyUnit(55.0, "%"), 1e-9)
        assertEquals(1.0, Units.fromWindyUnit(1.0, null), 1e-9)
    }

    @Test
    fun `wind direction from u and v`() {
        assertEquals(0.0, Units.windDirection(0.0, -1.0), 1e-9) // from the north
        assertEquals(90.0, Units.windDirection(-1.0, 0.0), 1e-9) // from the east
        assertEquals(180.0, Units.windDirection(0.0, 1.0), 1e-9) // from the south
        assertEquals(270.0, Units.windDirection(1.0, 0.0), 1e-9) // from the west
        assertEquals(5.0, Units.windSpeed(3.0, 4.0), 1e-9)
        assertEquals("NO", Units.compassPoint(315.0))
        assertEquals("N", Units.compassPoint(359.0))
        assertEquals("SSO", Units.compassPoint(202.5))
    }

    @Test
    fun `dew point and feels-like temperature`() {
        assertEquals(9.3, Units.dewPoint(20.0, 50.0), 0.1)
        assertEquals(50.0, Units.relativeHumidity(20.0, Units.dewPoint(20.0, 50.0)), 0.01)
        assertEquals(-5.24, Units.windChill(0.0, 20.0), 0.1)
        assertEquals(40.4, Units.heatIndex(32.0, 70.0), 0.5)
        assertEquals(18.0, Units.apparentTemperature(18.0, 60.0, 10.0), 1e-9) // neutral zone
    }

    @Test
    fun `sunrise and sunset in Lisbon on the summer solstice`() {
        val t = SunCalculator.sunTimes(LocalDate.of(2026, 6, 21), 38.7223, -9.1393)
        // Reference values: 06:12 and 21:05 Lisbon time (UTC+1)
        assertWithin(Instant.parse("2026-06-21T05:12:00Z"), t.sunrise!!, Duration.ofMinutes(4))
        assertWithin(Instant.parse("2026-06-21T20:05:00Z"), t.sunset!!, Duration.ofMinutes(4))

        val lisbon = ZoneId.of("Europe/Lisbon")
        assertTrue(SunCalculator.isDaylight(Instant.parse("2026-06-21T12:00:00Z"), 38.72, -9.14, lisbon))
        assertFalse(SunCalculator.isDaylight(Instant.parse("2026-06-21T23:00:00Z"), 38.72, -9.14, lisbon))
    }

    @Test
    fun `polar night without sunrise`() {
        val t = SunCalculator.sunTimes(LocalDate.of(2026, 12, 21), 78.22, 15.65) // Svalbard
        assertEquals(null, t.sunrise)
        assertFalse(t.polarDay)
    }

    private fun assertWithin(expected: Instant, actual: Instant, tolerance: Duration) {
        val diff = Duration.between(expected, actual).abs()
        assertTrue("Esperado ~$expected, obtido $actual", diff <= tolerance)
    }
}
