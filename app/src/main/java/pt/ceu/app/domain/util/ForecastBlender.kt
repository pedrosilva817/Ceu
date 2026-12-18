package pt.ceu.app.domain.util

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition

/**
 * Blended forecast: a weighted average of several models (a "poor man's ensemble"), the same idea
 * commercial services use before correcting with observations.
 *
 * - Continuous values (temperature, wind, pressure…): weighted average.
 * - Wind direction: vector mean, also weighted by speed.
 * - Precipitation probability: weighted share of models that predict precipitation,
 *   combined with the models' own probability when they provide one.
 * - Condition: rain only when at least 60 % of the weight predicts ≥ 0.2 mm (and the mean
 *   reaches it); then the condition with the most weight within that group is chosen.
 * - Spread: difference between the warmest and the coldest model, to show agreement.
 */
object ForecastBlender {

    /** Hourly precipitation from which a model "predicts rain" (less is a trace, not rain). */
    const val WET_HOUR_MM = 0.2

    /**
     * Weighted share of models that must agree before an hour shows rain. Above a simple majority,
     * so the app says "rain" only when the models clearly agree; the probability still shows doubt.
     */
    const val WET_AGREEMENT = 0.6

    /** Lighter amounts (from 0.1 mm) show as drizzle, but only when nearly all models agree. */
    const val DRIZZLE_HOUR_MM = 0.1
    const val DRIZZLE_AGREEMENT = 0.8

    /** Daily precipitation from which a model "predicts rain" on that day. */
    const val WET_DAY_MM = 1.0

    data class Member(val modelId: String, val forecast: Forecast)

    /**
     * @param weight a model's weight as a function of lead time in hours.
     */
    fun blend(
        members: List<Member>,
        modelId: String,
        now: Instant,
        weight: (modelId: String, leadHours: Long) -> Double,
    ): Forecast {
        require(members.isNotEmpty()) { "No models to blend" }
        val base = members.first().forecast
        val start = now.truncatedTo(ChronoUnit.HOURS)

        val hourly = members
            .flatMap { m -> m.forecast.hourly.map { it.time } }
            .distinct()
            .sorted()
            .mapNotNull { time ->
                val lead = Duration.between(start, time).toHours().coerceAtLeast(0)
                val entries = members.mapNotNull { m ->
                    m.forecast.hourly.firstOrNull { it.time == time }
                        ?.let { Weighted(it, weight(m.modelId, lead)) }
                }.filter { it.w > 0 }
                if (entries.isEmpty()) null else blendHour(time, entries)
            }

        val today = start.atZone(base.timeZone).toLocalDate()
        val daily = members
            .flatMap { m -> m.forecast.daily.map { it.date } }
            .distinct()
            .sorted()
            .mapNotNull { date ->
                val lead = ChronoUnit.DAYS.between(today, date).coerceAtLeast(0) * 24
                val entries = members.mapNotNull { m ->
                    m.forecast.daily.firstOrNull { it.date == date }
                        ?.let { Weighted(it, weight(m.modelId, lead)) }
                }.filter { it.w > 0 }
                if (entries.isEmpty()) null else blendDay(date, entries)
            }

        val current = hourly.minByOrNull { abs(Duration.between(it.time, now).seconds) }?.toCurrent()
            ?: base.current

        return base.copy(
            modelId = modelId,
            fetchedAt = now,
            current = current,
            hourly = hourly,
            daily = daily,
        )
    }

    private class Weighted<T>(val v: T, val w: Double)

    private fun blendHour(time: Instant, e: List<Weighted<HourlyForecast>>): HourlyForecast {
        val temps = e.map { it.v.temperatureC }
        val wetShare = share(e) { h -> h.precipitationMm?.let { it >= WET_HOUR_MM } ?: h.condition.isPrecipitation }
        val meanPrecip = mean(e) { it.precipitationMm }
        val wet = wetShare >= WET_AGREEMENT && (meanPrecip == null || meanPrecip >= WET_HOUR_MM)
        val drizzle = !wet && share(e) { h -> (h.precipitationMm ?: 0.0) >= DRIZZLE_HOUR_MM } >= DRIZZLE_AGREEMENT
        val ownPop = mean(e) { it.precipitationProbability?.toDouble() }
        return HourlyForecast(
            time = time,
            temperatureC = mean(e) { it.temperatureC }!!,
            condition = if (drizzle) WeatherCondition.DRIZZLE else condition(e.map { Weighted(it.v.condition, it.w) }, wet),
            isDay = share(e) { it.isDay } >= 0.5,
            precipitationProbability = probability(wetShare, ownPop),
            precipitationMm = meanPrecip,
            apparentTemperatureC = mean(e) { it.apparentTemperatureC },
            relativeHumidity = mean(e) { it.relativeHumidity?.toDouble() }?.roundToInt(),
            dewPointC = mean(e) { it.dewPointC },
            pressureHpa = mean(e) { it.pressureHpa },
            windSpeedKmh = mean(e) { it.windSpeedKmh },
            windGustKmh = mean(e) { it.windGustKmh },
            windDirectionDeg = direction(e.map { Triple(it.v.windDirectionDeg, it.v.windSpeedKmh, it.w) }),
            cloudCoverPct = mean(e) { it.cloudCoverPct?.toDouble() }?.roundToInt(),
            visibilityKm = mean(e) { it.visibilityKm },
            uvIndex = mean(e) { it.uvIndex },
            temperatureSpreadC = spread(temps),
            modelCount = e.size,
        )
    }

    private fun blendDay(date: LocalDate, e: List<Weighted<DailyForecast>>): DailyForecast {
        val wetShare = share(e) { (it.precipitationSumMm ?: 0.0) >= WET_DAY_MM }
        val ownPop = mean(e) { it.precipitationProbability?.toDouble() }
        return DailyForecast(
            date = date,
            minC = mean(e) { it.minC }!!,
            maxC = mean(e) { it.maxC }!!,
            condition = condition(e.map { Weighted(it.v.condition, it.w) }, wetShare >= WET_AGREEMENT),
            precipitationProbability = probability(wetShare, ownPop),
            precipitationSumMm = mean(e) { it.precipitationSumMm },
            sunrise = e.firstNotNullOfOrNull { it.v.sunrise },
            sunset = e.firstNotNullOfOrNull { it.v.sunset },
            uvIndexMax = mean(e) { it.uvIndexMax },
            windSpeedMaxKmh = mean(e) { it.windSpeedMaxKmh },
            windGustMaxKmh = mean(e) { it.windGustMaxKmh },
            temperatureSpreadC = maxOf(spread(e.map { it.v.maxC }) ?: 0.0, spread(e.map { it.v.minC }) ?: 0.0)
                .takeIf { e.size > 1 },
            modelCount = e.size,
        )
    }

    /** Weighted average of only the models that have the value; null if none has it. */
    private fun <T> mean(e: List<Weighted<T>>, value: (T) -> Double?): Double? {
        var sum = 0.0
        var weights = 0.0
        e.forEach { w -> value(w.v)?.let { sum += it * w.w; weights += w.w } }
        return if (weights > 0) sum / weights else null
    }

    private fun <T> share(e: List<Weighted<T>>, predicate: (T) -> Boolean): Double {
        val total = e.sumOf { it.w }
        return if (total > 0) e.filter { predicate(it.v) }.sumOf { it.w } / total else 0.0
    }

    private fun probability(wetShare: Double, ownPop: Double?): Int {
        val agreement = wetShare * 100
        return (if (ownPop != null) (agreement + ownPop) / 2 else agreement).roundToInt().coerceIn(0, 100)
    }

    private fun spread(values: List<Double>): Double? =
        if (values.size > 1) values.max() - values.min() else null

    /** [wet] decides the group ("wet" or "dry"); within it, the condition with the most weight. */
    private fun condition(e: List<Weighted<WeatherCondition>>, wet: Boolean): WeatherCondition {
        val group = e.filter { it.v.isPrecipitation == wet }.ifEmpty {
            return if (wet) WeatherCondition.DRIZZLE else WeatherCondition.CLOUDY
        }
        return group
            .groupBy { it.v }
            .mapValues { (_, list) -> list.sumOf { it.w } }
            .entries
            .sortedWith(compareByDescending<Map.Entry<WeatherCondition, Double>> { it.value }.thenByDescending { it.key.severity })
            .first().key
    }

    /** Vector mean (stronger wind weighs more), in degrees 0–360. */
    private fun direction(values: List<Triple<Double?, Double?, Double>>): Double? {
        var x = 0.0
        var y = 0.0
        var any = false
        values.forEach { (deg, speed, w) ->
            if (deg == null) return@forEach
            val r = Math.toRadians(deg)
            val k = w * (speed ?: 1.0).coerceAtLeast(0.1)
            x += sin(r) * k
            y += cos(r) * k
            any = true
        }
        if (!any) return null
        return (Math.toDegrees(atan2(x, y)) + 360) % 360
    }

    private fun HourlyForecast.toCurrent() = CurrentConditions(
        time = time,
        temperatureC = temperatureC,
        condition = condition,
        isDay = isDay,
        apparentTemperatureC = apparentTemperatureC,
        relativeHumidity = relativeHumidity,
        dewPointC = dewPointC,
        pressureHpa = pressureHpa,
        windSpeedKmh = windSpeedKmh,
        windGustKmh = windGustKmh,
        windDirectionDeg = windDirectionDeg,
        visibilityKm = visibilityKm,
        uvIndex = uvIndex,
        precipitationMm = precipitationMm,
        cloudCoverPct = cloudCoverPct,
    )
}
