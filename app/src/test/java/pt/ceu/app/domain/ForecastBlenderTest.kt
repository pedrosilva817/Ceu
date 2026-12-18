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
import pt.ceu.app.domain.util.ForecastBlender
import pt.ceu.app.domain.util.ForecastBlender.Member

class ForecastBlenderTest {

    private val now = Instant.parse("2026-12-01T10:20:00Z")
    private val t0 = Instant.parse("2026-12-01T10:00:00Z")
    private val t1 = Instant.parse("2026-12-01T11:00:00Z")
    private val zone = ZoneId.of("Europe/Lisbon")

    private fun hour(
        time: Instant,
        temp: Double,
        condition: WeatherCondition = WeatherCondition.CLOUDY,
        precip: Double = 0.0,
        windDir: Double? = null,
    ) = HourlyForecast(time, temp, condition, isDay = true, precipitationMm = precip, windSpeedKmh = 10.0, windDirectionDeg = windDir)

    private fun forecast(id: String, hourly: List<HourlyForecast>, daily: List<DailyForecast> = emptyList()) = Forecast(
        latitude = 41.38,
        longitude = -8.76,
        source = ForecastSource.OPEN_METEO,
        modelId = id,
        timeZone = zone,
        fetchedAt = now,
        current = CurrentConditions(now, hourly.first().temperatureC, hourly.first().condition, true),
        hourly = hourly,
        daily = daily,
    )

    private val weights = mapOf("a" to 2.0, "b" to 1.0, "c" to 1.0)
    private fun blend(vararg members: Member) =
        ForecastBlender.blend(members.toList(), "blend", now, { id, _ -> weights.getValue(id) })

    @Test
    fun `temperature is the weighted mean and the spread is recorded`() {
        val f = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0)))),
            Member("b", forecast("b", listOf(hour(t0, 16.0)))),
        )
        assertEquals("blend", f.modelId)
        assertEquals(12.0, f.hourly[0].temperatureC, 1e-9) // (10·2 + 16·1) / 3
        assertEquals(6.0, f.hourly[0].temperatureSpreadC!!, 1e-9)
        assertEquals(2, f.hourly[0].modelCount)
        assertEquals(12.0, f.current.temperatureC, 1e-9)
    }

    @Test
    fun `rain needs clear agreement between models and gives the probability`() {
        val split = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0, WeatherCondition.RAIN, precip = 1.2)))),
            Member("b", forecast("b", listOf(hour(t0, 10.0, WeatherCondition.CLOUDY)))),
            Member("c", forecast("c", listOf(hour(t0, 10.0, WeatherCondition.PARTLY_CLOUDY)))),
        )
        // "a" weighs 2 of 4: only half say rain → not shown as rain, but 50 % chance.
        assertEquals(WeatherCondition.CLOUDY, split.hourly[0].condition)
        assertEquals(50, split.hourly[0].precipitationProbability)

        val f = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0, WeatherCondition.RAIN, precip = 1.2)))),
            Member("b", forecast("b", listOf(hour(t0, 10.0, WeatherCondition.RAIN, precip = 0.8)))),
            Member("c", forecast("c", listOf(hour(t0, 10.0, WeatherCondition.CLOUDY)))),
        )
        // 3 of 4 → rain, 75 %.
        assertEquals(WeatherCondition.RAIN, f.hourly[0].condition)
        assertEquals(75, f.hourly[0].precipitationProbability)

        val drizzle = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0, WeatherCondition.DRIZZLE, precip = 0.1)))),
            Member("b", forecast("b", listOf(hour(t0, 10.0, WeatherCondition.DRIZZLE, precip = 0.1)))),
        )
        // All models agree on light amounts → drizzle (not rain).
        assertEquals(WeatherCondition.DRIZZLE, drizzle.hourly[0].condition)

        val unsure = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0, WeatherCondition.CLOUDY)))),
            Member("b", forecast("b", listOf(hour(t0, 10.0, WeatherCondition.DRIZZLE, precip = 0.1)))),
        )
        // Only one model with a trace → dry.
        assertTrue(!unsure.hourly[0].condition.isPrecipitation)

        val dry = blend(
            Member("b", forecast("b", listOf(hour(t0, 10.0, WeatherCondition.RAIN, precip = 0.5)))),
            Member("a", forecast("a", listOf(hour(t0, 10.0, WeatherCondition.CLOUDY)))),
        )
        assertEquals(WeatherCondition.CLOUDY, dry.hourly[0].condition)
        assertEquals(33, dry.hourly[0].precipitationProbability)
    }

    @Test
    fun `wind direction uses a vector mean (350° and 10° give north)`() {
        val f = blend(
            Member("b", forecast("b", listOf(hour(t0, 10.0, windDir = 350.0)))),
            Member("c", forecast("c", listOf(hour(t0, 10.0, windDir = 10.0)))),
        )
        val dir = f.hourly[0].windDirectionDeg!!
        assertTrue("obtido $dir", dir < 0.5 || dir > 359.5)
    }

    @Test
    fun `a shorter model stops counting when its data ends`() {
        val f = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0)))),
            Member("b", forecast("b", listOf(hour(t0, 16.0), hour(t1, 20.0)))),
        )
        assertEquals(2, f.hourly.size)
        assertEquals(20.0, f.hourly[1].temperatureC, 1e-9)
        assertEquals(1, f.hourly[1].modelCount)
        assertNull(f.hourly[1].temperatureSpreadC)
    }

    @Test
    fun `daily blends highs, lows and agreement`() {
        val day = LocalDate.of(2026, 12, 1)
        fun d(min: Double, max: Double, rain: Double) =
            DailyForecast(day, min, max, WeatherCondition.CLOUDY, precipitationSumMm = rain)
        val f = blend(
            Member("a", forecast("a", listOf(hour(t0, 10.0)), listOf(d(8.0, 14.0, 0.0)))),
            Member("b", forecast("b", listOf(hour(t0, 10.0)), listOf(d(5.0, 17.0, 3.0)))),
        )
        val blended = f.daily.single()
        assertEquals(7.0, blended.minC, 1e-9)
        assertEquals(15.0, blended.maxC, 1e-9)
        assertEquals(3.0, blended.temperatureSpreadC!!, 1e-9)
        assertEquals(33, blended.precipitationProbability)
        assertEquals(1.0, blended.precipitationSumMm!!, 1e-9)
    }
}
