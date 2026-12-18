package pt.ceu.app.domain.util

import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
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

    /**
     * @param rainModels the [RainCalibration.MODELS] forecasts: when given, a day's chance of rain is
     * the calibrated chance from each model's 07–22 h total, and the icon shows rain only from 60 %.
     */
    fun apply(forecast: Forecast, rainModels: List<Forecast> = emptyList(), now: Instant = forecast.fetchedAt): Forecast {
        val zone = forecast.timeZone
        val today = now.atZone(zone).toLocalDate()
        fun waking(hours: List<HourlyForecast>) = hours
            .filter { it.time.atZone(zone).hour in WAKING_HOURS }
            .groupBy { it.time.atZone(zone).toLocalDate() }
        val byDate = waking(forecast.hourly)
        val rainByDate = rainModels.map { waking(it.hourly) }
        val daily = forecast.daily.map { day ->
            val hours = byDate[day.date].orEmpty()
            val totals = rainByDate.mapNotNull { m ->
                m[day.date]?.takeIf { it.size >= hours.size && it.size >= MIN_HOURS }
                    ?.mapNotNull(HourlyForecast::precipitationMm)?.sum()
            }
            val lead = ChronoUnit.DAYS.between(today, day.date).coerceAtLeast(0) + 0.5
            val calibrated = if (hours.size >= MIN_HOURS) RainCalibration.daily(totals, lead) else null
            if (calibrated != null) {
                val wet = RainCalibration.isRain(calibrated)
                val condition = when {
                    !wet -> ConditionRules.dominant(hours.filterNot { it.condition.isPrecipitation }, daytimeOnly = false)
                    hours.any { it.condition == WeatherCondition.THUNDERSTORM } -> WeatherCondition.THUNDERSTORM
                    else -> ForecastBlender.wetKind(
                        hours.map { it.condition }.filter { it.isPrecipitation }.ifEmpty { listOf(WeatherCondition.RAIN) },
                        light = RainCalibration.median(totals) < RainCalibration.DRIZZLE_DAY_MM,
                    )
                }
                day.copy(condition = condition, precipitationProbability = RainCalibration.percent(calibrated))
            } else if (hours.size < MIN_HOURS) {
                day // e.g. the last, partial day: the blended daily value (already calibrated on whole-day totals)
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
