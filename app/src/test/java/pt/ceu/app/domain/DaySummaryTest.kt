package pt.ceu.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.model.WeatherCondition.CLOUDY
import pt.ceu.app.domain.model.WeatherCondition.HEAVY_RAIN
import pt.ceu.app.domain.model.WeatherCondition.LIGHT_RAIN
import pt.ceu.app.domain.model.WeatherCondition.MOSTLY_CLEAR
import pt.ceu.app.domain.model.WeatherCondition.PARTLY_CLOUDY
import pt.ceu.app.domain.model.WeatherCondition.RAIN
import pt.ceu.app.domain.util.DaySummary

class DaySummaryTest {

    private val zone = ZoneId.of("Europe/Lisbon")
    private val day = LocalDate.of(2026, 12, 19)

    private fun hour(h: Int, condition: WeatherCondition, pop: Int = 0, step: Int = 1) = HourlyForecast(
        time = day.atTime(h, 0).atZone(zone).toInstant(),
        temperatureC = 12.0,
        condition = condition,
        isDay = h in 8..17,
        precipitationProbability = pop,
        stepHours = step,
    )

    /** IPMA's own daily value (for the whole 24 hours) says heavy rain. */
    private fun summary(hours: List<HourlyForecast>) = DaySummary.apply(
        Forecast(
            latitude = 41.38,
            longitude = -8.76,
            source = ForecastSource.IPMA,
            modelId = "ipma",
            timeZone = zone,
            fetchedAt = Instant.parse("2026-12-18T20:00:00Z"),
            current = CurrentConditions(time = hours.first().time, temperatureC = 12.0, condition = hours.first().condition, isDay = false),
            hourly = hours,
            daily = listOf(DailyForecast(day, 8.0, 15.0, HEAVY_RAIN, precipitationProbability = 90)),
        ),
    ).daily.single()

    @Test
    fun `rain only at night does not make it a rainy day`() {
        val s = summary((0..23).map { h -> if (h < 7) hour(h, RAIN, pop = 90) else hour(h, MOSTLY_CLEAR, pop = 5) })
        assertEquals(MOSTLY_CLEAR, s.condition)
        assertEquals(5, s.precipitationProbability)
    }

    @Test
    fun `the icon is the most frequent kind of rain, not the strongest`() {
        val hours = (0..23).map { h ->
            when (h) {
                in 9..14 -> hour(h, LIGHT_RAIN, pop = 80)
                15, 16 -> hour(h, HEAVY_RAIN, pop = 95)
                17 -> hour(h, RAIN, pop = 90)
                else -> hour(h, CLOUDY, pop = 30)
            }
        }
        val s = summary(hours)
        assertEquals(LIGHT_RAIN, s.condition)
        assertEquals(95, s.precipitationProbability)
    }

    @Test
    fun `a single rainy hour keeps the dry sky`() {
        val s = summary((7..23).map { h -> if (h == 12) hour(h, RAIN, pop = 60) else hour(h, PARTLY_CLOUDY, pop = 20) })
        assertEquals(PARTLY_CLOUDY, s.condition)
        assertEquals(60, s.precipitationProbability)
    }

    @Test
    fun `rain until midnight counts`() {
        val s = summary((7..23).map { h -> if (h >= 21) hour(h, RAIN, pop = 90) else hour(h, CLOUDY, pop = 10) })
        assertEquals(RAIN, s.condition)
    }

    @Test
    fun `3-hourly rows count for three hours`() {
        val s = summary(listOf(9, 12, 15, 18, 21).map { h -> hour(h, if (h == 15) RAIN else CLOUDY, pop = 40, step = 3) })
        assertEquals(RAIN, s.condition)
    }

    @Test
    fun `too few hours keep the source's daily value`() {
        val s = summary(listOf(hour(21, CLOUDY), hour(22, CLOUDY)))
        assertEquals(HEAVY_RAIN, s.condition)
        assertEquals(90, s.precipitationProbability)
    }
}
