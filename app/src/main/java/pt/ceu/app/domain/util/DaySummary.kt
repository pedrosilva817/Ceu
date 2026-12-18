package pt.ceu.app.domain.util

import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition

/**
 * A day's icon and chance of rain describe the hours people are awake, not the whole 24 hours.
 * Rain at 00:00–01:00 belongs to the night: it stays visible in the hourly forecast and in the
 * day's total (mm), but it no longer turns the whole day into a "rainy day".
 */
object DaySummary {

    /** Local hours that count for the summary: 07:00 to 22:59. */
    val WAKING_HOURS = 7..22

    /** A day only shows rain if these hours add up to at least this much (mm); less is drizzle at most. */
    const val MIN_RAIN_MM = 1.0

    /** With fewer hours than this left (e.g. today, late in the evening), the model's daily value is kept. */
    const val MIN_HOURS = 4

    fun apply(forecast: Forecast): Forecast {
        val byDate = forecast.hourly
            .filter { it.time.atZone(forecast.timeZone).hour in WAKING_HOURS }
            .groupBy { it.time.atZone(forecast.timeZone).toLocalDate() }
        val daily = forecast.daily.map { day ->
            val hours = byDate[day.date].orEmpty()
            if (hours.size < MIN_HOURS) {
                day
            } else {
                var condition = ConditionRules.dominant(hours, daytimeOnly = false)
                val rainMm = hours.mapNotNull(HourlyForecast::precipitationMm).takeIf { it.isNotEmpty() }?.sum()
                if (condition.isPrecipitation && condition != WeatherCondition.THUNDERSTORM && rainMm != null && rainMm < MIN_RAIN_MM) {
                    // Too little for "rain": drizzle if it really is wet for a while (hourly drizzle is
                    // only shown when nearly all models agree), otherwise the dry condition.
                    condition = if (hours.count { it.condition.isPrecipitation } >= 2) {
                        WeatherCondition.DRIZZLE
                    } else {
                        ConditionRules.dominant(hours.filterNot { it.condition.isPrecipitation }, daytimeOnly = false)
                    }
                }
                day.copy(
                    condition = condition,
                    precipitationProbability = hours.mapNotNull(HourlyForecast::precipitationProbability).maxOrNull()
                        ?: day.precipitationProbability,
                )
            }
        }
        return forecast.copy(daily = daily)
    }
}
