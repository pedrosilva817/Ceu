package pt.ceu.app.domain.util

import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition

/**
 * A day's icon and chance of rain describe the hours people are awake (07:00 to midnight), not the
 * whole 24 hours. Rain at night stays visible in the hourly forecast but does not turn the whole
 * day into a "rainy day".
 *
 * - The day shows rain if it rains for at least [MIN_WET_HOURS] of those hours; the icon is then the
 *   most frequent kind of rain (light rain, rain, heavy rain, thunder…), not the strongest.
 * - Otherwise it is the most frequent dry sky.
 * - The chance is the highest chance among those hours.
 * - Days without enough hours (IPMA has hourly data for ~6 days) keep IPMA's own daily value.
 */
object DaySummary {

    /** Local hours that count for the summary: 07:00 to 23:59. */
    val WAKING_HOURS = 7..23

    /** Fewer hours than this and the source's daily value is kept. */
    const val MIN_HOURS = 4

    /** Hours of rain (in the waking hours) needed to call it a rainy day. */
    const val MIN_WET_HOURS = 2

    fun apply(forecast: Forecast): Forecast {
        val zone = forecast.timeZone
        val byDate = forecast.hourly
            .filter { it.time.atZone(zone).hour in WAKING_HOURS }
            .groupBy { it.time.atZone(zone).toLocalDate() }
        val daily = forecast.daily.map { day ->
            val hours = byDate[day.date].orEmpty()
            if (hours.size < MIN_HOURS) return@map day
            day.copy(
                condition = condition(hours),
                precipitationProbability = hours.mapNotNull(HourlyForecast::precipitationProbability).maxOrNull()
                    ?: day.precipitationProbability,
            )
        }
        return forecast.copy(daily = daily)
    }

    /** The waking hours' condition; each row counts for the hours it stands for (1 or 3). */
    fun condition(hours: List<HourlyForecast>): WeatherCondition {
        val (wet, dry) = hours.partition { it.condition.isPrecipitation }
        val pool = if (wet.sumOf { it.stepHours } >= MIN_WET_HOURS) wet else dry.ifEmpty { wet }
        return pool.groupBy { it.condition }
            .mapValues { (_, rows) -> rows.sumOf { it.stepHours } }
            // A tie goes to the more severe condition.
            .maxWith(compareBy<Map.Entry<WeatherCondition, Int>> { it.value }.thenBy { it.key.severity })
            .key
    }
}
