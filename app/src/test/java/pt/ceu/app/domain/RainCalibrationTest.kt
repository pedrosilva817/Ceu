package pt.ceu.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.util.DaySummary
import pt.ceu.app.domain.util.ForecastBlender
import pt.ceu.app.domain.util.ForecastBlender.Member
import pt.ceu.app.domain.util.RainCalibration

class RainCalibrationTest {

    private fun chance(vararg mm: Double, lead: Double = 0.5) = RainCalibration.hourly(mm.toList(), lead)!!

    @Test
    fun `chance grows with agreement and amount and never claims certainty`() {
        val none = chance(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val half = chance(0.0, 0.0, 0.0, 0.4, 0.5, 0.6)
        val allLight = chance(0.2, 0.2, 0.2, 0.2, 0.2, 0.2)
        val allHeavy = chance(2.0, 2.5, 3.0, 1.8, 2.2, 4.0)
        assertTrue(none < 0.05)
        assertTrue(half in 0.2..0.5)
        assertTrue("light everywhere is not a sure thing: $allLight", allLight < RainCalibration.RAIN_FROM_PCT / 100.0)
        assertTrue("heavy everywhere is very likely: $allHeavy", allHeavy in 0.85..0.97)
        assertTrue(none < half && half < allLight && allLight < allHeavy)
    }

    @Test
    fun `further ahead, full agreement is less certain`() {
        val all = doubleArrayOf(1.0, 1.0, 1.0, 1.0, 1.0, 1.0)
        assertTrue(chance(*all, lead = 6.0) < chance(*all, lead = 0.5))
    }

    @Test
    fun `icon follows the percentage as shown`() {
        assertTrue(RainCalibration.isRain(0.598)) // shown as 60 % → rain icon
        assertTrue(!RainCalibration.isRain(0.594)) // shown as 59 % → no rain icon
    }

    @Test
    fun `too few models gives no calibrated chance`() {
        assertNull(RainCalibration.hourly(listOf(1.0, 1.0, 1.0), 0.5))
    }

    // ---------- Blend: icon and percentage agree ----------

    private val zone = ZoneId.of("Europe/Lisbon")
    private val now = Instant.parse("2026-12-19T10:20:00Z")
    private val t0 = Instant.parse("2026-12-19T11:00:00Z")

    private fun model(id: String, mm: Double, condition: WeatherCondition = if (mm >= 0.1) WeatherCondition.RAIN else WeatherCondition.CLOUDY) =
        Member(
            id,
            Forecast(
                41.38, -8.76, ForecastSource.OPEN_METEO, id, zone, now,
                CurrentConditions(t0, 12.0, condition, true),
                hourly = listOf(HourlyForecast(t0, 12.0, condition, isDay = true, precipitationMm = mm)),
                daily = emptyList(),
            ),
        )

    private fun blend(vararg mm: Double, aromeDry: Boolean = true): HourlyForecast {
        val members = RainCalibration.MODELS.mapIndexed { i, id -> model(id, mm[i]) } +
            listOfNotNull(if (aromeDry) model("meteofrance_seamless", 0.0) else null)
        return ForecastBlender.blend(members, "blend", now, { id, _ -> if (id == "gem_seamless" || id == "jma_seamless") 0.0 else 1.0 }, RainCalibration.MODELS)
            .hourly.single()
    }

    @Test
    fun `models half wet show cloud with a low chance, not rain`() {
        val h = blend(0.0, 0.0, 0.0, 0.4, 0.5, 0.6)
        assertEquals(WeatherCondition.CLOUDY, h.condition)
        assertTrue(h.precipitationProbability!! < 60)
    }

    @Test
    fun `clear agreement on real rain shows rain from 60 percent`() {
        val h = blend(1.5, 2.0, 1.2, 1.8, 2.5, 1.0) // median 1.65 mm/h: most rain here is light
        assertEquals(WeatherCondition.LIGHT_RAIN, h.condition)
        assertTrue(h.precipitationProbability!! >= 60)
    }

    @Test
    fun `intensity follows the amount, drizzle is never claimed`() {
        assertEquals(WeatherCondition.RAIN, blend(2.5, 3.0, 2.2, 1.8, 2.6, 2.0).condition)
        assertEquals(WeatherCondition.HEAVY_RAIN, blend(6.0, 7.5, 5.2, 4.8, 8.0, 5.5).condition)
        // A light but sure wet hour is light rain, not drizzle.
        val light = RainCalibration.intensity(0.2, RainCalibration.RAIN_HOUR_MM, RainCalibration.HEAVY_HOUR_MM)
        assertEquals(WeatherCondition.LIGHT_RAIN, light)
    }

    @Test
    fun `AROME's dry coast does not cancel the rain`() {
        // Météo-France says 0 mm (as it does on the Portuguese coast); it is not a rain model.
        val h = blend(1.5, 2.0, 1.2, 1.8, 2.5, 1.0, aromeDry = true)
        assertEquals(1.666, h.precipitationMm!!, 0.01)
    }

    @Test
    fun `day chance comes from each model's waking-hours total`() {
        val day = LocalDate.of(2026, 12, 20)
        fun f(id: String, mmPerHour: Double) = Forecast(
            41.38, -8.76, ForecastSource.OPEN_METEO, id, zone, now,
            CurrentConditions(t0, 12.0, WeatherCondition.CLOUDY, true),
            hourly = (0..23).map { h ->
                HourlyForecast(day.atTime(h, 0).atZone(zone).toInstant(), 12.0, if (mmPerHour > 0) WeatherCondition.RAIN else WeatherCondition.CLOUDY, h in 8..17, precipitationMm = mmPerHour)
            },
            daily = listOf(DailyForecast(day, 9.0, 14.0, WeatherCondition.RAIN, precipitationProbability = 90)),
        )
        val dry = f("blend", 0.0).copy(hourly = f("blend", 0.0).hourly)
        val wetModels = RainCalibration.MODELS.map { f(it, 0.5) } // 8 mm over 07–22 h each
        val dryModels = RainCalibration.MODELS.map { f(it, 0.0) }

        val wet = DaySummary.apply(dry, wetModels, now).daily.single()
        assertTrue(wet.condition.isPrecipitation)
        assertTrue(wet.precipitationProbability!! >= 90)

        val sunny = DaySummary.apply(dry, dryModels, now).daily.single()
        assertEquals(WeatherCondition.CLOUDY, sunny.condition)
        assertTrue(sunny.precipitationProbability!! < 10)
    }
}
