package pt.ceu.app.domain.util

import java.time.ZoneId
import kotlin.math.roundToInt
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.HourlyForecast

/** Builds the daily forecast from the hourly one, for sources that only provide time series. */
object DailyAggregator {

    fun aggregate(
        hourly: List<HourlyForecast>,
        zone: ZoneId,
        latitude: Double,
        longitude: Double,
        maxDays: Int = 10,
    ): List<DailyForecast> =
        hourly
            .groupBy { it.time.atZone(zone).toLocalDate() }
            .toSortedMap()
            .entries
            .take(maxDays)
            .map { (date, hours) ->
                val sun = SunCalculator.sunTimes(date, latitude, longitude)
                val precip = hours.mapNotNull { it.precipitationMm }
                DailyForecast(
                    date = date,
                    minC = hours.minOf { it.temperatureC },
                    maxC = hours.maxOf { it.temperatureC },
                    condition = ConditionRules.dominant(hours),
                    precipitationProbability = hours.mapNotNull { it.precipitationProbability }.maxOrNull(),
                    precipitationSumMm = if (precip.isEmpty()) null else (precip.sum() * 10).roundToInt() / 10.0,
                    sunrise = sun.sunrise,
                    sunset = sun.sunset,
                    uvIndexMax = hours.mapNotNull { it.uvIndex }.maxOrNull(),
                    windSpeedMaxKmh = hours.mapNotNull { it.windSpeedKmh }.maxOrNull(),
                    windGustMaxKmh = hours.mapNotNull { it.windGustKmh }.maxOrNull(),
                )
            }
}
