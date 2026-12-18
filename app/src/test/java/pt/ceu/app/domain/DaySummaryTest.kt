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
import pt.ceu.app.domain.util.DaySummary

class DaySummaryTest {

    private val zone = ZoneId.of("Europe/Lisbon")
    private val day = LocalDate.of(2026, 12, 19)

    private fun hour(h: Int, condition: WeatherCondition, pop: Int = 0, mm: Double = if (condition.isPrecipitation) 1.0 else 0.0) = HourlyForecast(
        time = day.atTime(h, 0).atZone(zone).toInstant(),
        temperatureC = 12.0,
        condition = condition,
        isDay = h in 8..17,
        precipitationProbability = pop,
        precipitationMm = mm,
    )

    /** The model's daily value says "rain" (worst hour of the 24). */
    private fun forecast(hours: List<HourlyForecast>) = Forecast(
        latitude = 41.38,
        longitude = -8.76,
        source = ForecastSource.OPEN_METEO,
        modelId = "blend",
        timeZone = zone,
        fetchedAt = Instant.parse("2026-12-18T20:00:00Z"),
        current = CurrentConditions(time = hours.first().time, temperatureC = 12.0, condition = hours.first().condition, isDay = false),
        hourly = hours,
        daily = listOf(DailyForecast(day, 8.0, 15.0, WeatherCondition.RAIN, precipitationProbability = 90, precipitationSumMm = 3.0)),
    )

    @Test
    fun `rain only just after midnight does not make it a rainy day`() {
        val hours = (0..23).map { h ->
            when (h) {
                0, 1 -> hour(h, WeatherCondition.RAIN, pop = 90)
                else -> hour(h, if (h in 8..17) WeatherCondition.MOSTLY_CLEAR else WeatherCondition.CLEAR, pop = 5)
            }
        }
        val summary = DaySummary.apply(forecast(hours)).daily.single()

        assertEquals(WeatherCondition.MOSTLY_CLEAR, summary.condition)
        assertEquals(5, summary.precipitationProbability)
        assertEquals(3.0, summary.precipitationSumMm!!, 1e-9) // the night's rain still counts in the total
    }

    @Test
    fun `rain in the afternoon or evening is still a rainy day`() {
        val hours = (0..23).map { h ->
            if (h in 16..20) hour(h, WeatherCondition.RAIN, pop = 80) else hour(h, WeatherCondition.PARTLY_CLOUDY, pop = 10)
        }
        val summary = DaySummary.apply(forecast(hours)).daily.single()

        assertEquals(WeatherCondition.RAIN, summary.condition)
        assertEquals(80, summary.precipitationProbability)
    }

    @Test
    fun `a single passing shower does not decide the day`() {
        val hours = (0..23).map { h ->
            if (h == 14) hour(h, WeatherCondition.RAIN, pop = 60) else hour(h, WeatherCondition.CLOUDY, pop = 20)
        }
        assertEquals(WeatherCondition.CLOUDY, DaySummary.apply(forecast(hours)).daily.single().condition)
    }

    @Test
    fun `certain drizzle adding up to under 1 mm is a drizzly day, not a rainy one`() {
        val hours = (0..23).map { h ->
            if (h in 10..13) hour(h, WeatherCondition.RAIN, pop = 90, mm = 0.2) else hour(h, WeatherCondition.CLOUDY, pop = 20)
        }
        assertEquals(WeatherCondition.DRIZZLE, DaySummary.apply(forecast(hours)).daily.single().condition)
    }

    @Test
    fun `too few hours left keeps the model's daily value`() {
        val hours = (21..23).map { hour(it, WeatherCondition.CLEAR) }
        val summary = DaySummary.apply(forecast(hours)).daily.single()

        assertEquals(WeatherCondition.RAIN, summary.condition)
        assertEquals(90, summary.precipitationProbability)
    }
}
