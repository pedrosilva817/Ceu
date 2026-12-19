package pt.ceu.app.ui

import java.time.Instant
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.domain.model.AirQuality
import pt.ceu.app.domain.model.AqiHour
import pt.ceu.app.domain.model.AqiScale
import pt.ceu.app.domain.model.DistanceUnit
import pt.ceu.app.domain.model.PrecipitationUnit
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.domain.util.Units
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.main.ForecastUiMapper

class FormatsTest {

    @After
    fun back24h() {
        TimeFormat.use24h = true
    }

    @Test
    fun `beaufort scale`() {
        assertEquals(0, Units.kmhToBeaufort(0.5))
        assertEquals(3, Units.kmhToBeaufort(15.0))
        assertEquals(6, Units.kmhToBeaufort(45.0))
        assertEquals(12, Units.kmhToBeaufort(130.0))
    }

    @Test
    fun `wind, rain and distance in other units`() {
        val us = UnitFormatter(TemperatureUnit.FAHRENHEIT, WindSpeedUnit.MPH, PrecipitationUnit.INCH, DistanceUnit.MILE)
        assertEquals("59°", us.temp(15.0))
        assertEquals("10 mph", us.wind(16.0))
        assertEquals("0,10 in", us.precipitation(2.54))
        assertEquals("0 in", us.precipitation(0.0))
        assertEquals("6,2 mi", us.visibility(10.0))
        assertEquals("4 Bft", UnitFormatter(windUnit = WindSpeedUnit.BEAUFORT).wind(25.0))
    }

    @Test
    fun `12-hour times`() {
        val zone = ZoneId.of("Europe/Lisbon")
        val t = Instant.parse("2026-12-18T13:00:00Z")
        assertEquals("13:00", TimeFormat.hourLabel(t, zone))
        TimeFormat.use24h = false
        assertEquals("1 PM", TimeFormat.hourLabel(t, zone))
        assertEquals("1:00 PM", TimeFormat.time(t, zone))
    }

    @Test
    fun `US air quality index`() {
        val now = Instant.parse("2026-12-18T11:00:00Z")
        val air = AirQuality(now, europeanAqi = 32, usAqi = 120, hourly = listOf(AqiHour(now, 32, 120)))
        val zone = ZoneId.of("Europe/Lisbon")
        val us = ForecastUiMapper(UnitFormatter(), now, aqiScale = AqiScale.US).airQuality(air, zone)
        assertEquals(120, us.aqi)
        assertEquals("Prejudicial a grupos sensíveis", us.level)
        assertEquals(AqiScale.US, us.scale)
        val eu = ForecastUiMapper(UnitFormatter(), now).airQuality(air, zone)
        assertEquals(32, eu.aqi)
        assertEquals("Razoável", eu.level)
        // Without a US value it falls back to the European index.
        assertEquals(AqiScale.EU, ForecastUiMapper(UnitFormatter(), now, aqiScale = AqiScale.US).airQuality(air.copy(usAqi = null), zone).scale)
    }
}
