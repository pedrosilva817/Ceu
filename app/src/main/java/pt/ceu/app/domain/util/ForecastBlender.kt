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
 * - Rain: with the [RainCalibration] models available, a chance calibrated against observations;
 *   the icon shows rain only from 60 %, so icon and percentage agree. Otherwise (other regions'
 *   gaps) the older rule: at least 60 % of the weight predicts ≥ 0.2 mm.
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
        rainModels: Collection<String> = emptyList(),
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
                val all = members.mapNotNull { m -> m.forecast.hourly.firstOrNull { it.time == time }?.let { m.modelId to it } }
                val entries = all.map { (id, h) -> Weighted(h, weight(id, lead)) }.filter { it.w > 0 }
                val rain = all.filter { it.first in rainModels }.map { it.second }
                if (entries.isEmpty()) null else blendHour(time, entries, rain, lead / 24.0)
            }

        val today = start.atZone(base.timeZone).toLocalDate()
        val daily = members
            .flatMap { m -> m.forecast.daily.map { it.date } }
            .distinct()
            .sorted()
            .mapNotNull { date ->
                val lead = ChronoUnit.DAYS.between(today, date).coerceAtLeast(0) * 24
                val all = members.mapNotNull { m -> m.forecast.daily.firstOrNull { it.date == date }?.let { m.modelId to it } }
                val entries = all.map { (id, d) -> Weighted(d, weight(id, lead)) }.filter { it.w > 0 }
                val rain = all.filter { it.first in rainModels }.map { it.second }
                if (entries.isEmpty()) null else blendDay(date, entries, rain, lead / 24.0 + 0.5)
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

    private fun blendHour(
        time: Instant,
        e: List<Weighted<HourlyForecast>>,
        rainModels: List<HourlyForecast> = emptyList(),
        leadDays: Double = 0.0,
    ): HourlyForecast {
        val temps = e.map { it.v.temperatureC }
        val amounts = rainModels.mapNotNull { it.precipitationMm }
        val calibrated = RainCalibration.hourly(amounts, leadDays)
        val condition: WeatherCondition
        val probability: Int
        val precipMm: Double?
        if (calibrated != null) {
            val wet = RainCalibration.isRain(calibrated)
            condition = if (wet) {
                wetKind(
                    rainModels.map { it.condition },
                    RainCalibration.intensity(RainCalibration.median(amounts), RainCalibration.RAIN_HOUR_MM, RainCalibration.HEAVY_HOUR_MM),
                )
            } else {
                condition(e.map { Weighted(it.v.condition, it.w) }, wet = false)
            }
            probability = RainCalibration.percent(calibrated)
            precipMm = amounts.average()
        } else {
            val wetShare = share(e) { h -> h.precipitationMm?.let { it >= WET_HOUR_MM } ?: h.condition.isPrecipitation }
            val meanPrecip = mean(e) { it.precipitationMm }
            val wet = wetShare >= WET_AGREEMENT && (meanPrecip == null || meanPrecip >= WET_HOUR_MM)
            val drizzle = !wet && share(e) { h -> (h.precipitationMm ?: 0.0) >= DRIZZLE_HOUR_MM } >= DRIZZLE_AGREEMENT
            condition = if (drizzle) WeatherCondition.DRIZZLE else condition(e.map { Weighted(it.v.condition, it.w) }, wet)
            probability = probability(wetShare, mean(e) { it.precipitationProbability?.toDouble() })
            precipMm = meanPrecip
        }
        return HourlyForecast(
            time = time,
            temperatureC = mean(e) { it.temperatureC }!!,
            condition = condition,
            isDay = share(e) { it.isDay } >= 0.5,
            precipitationProbability = probability,
            precipitationMm = precipMm,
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

    private fun blendDay(
        date: LocalDate,
        e: List<Weighted<DailyForecast>>,
        rainModels: List<DailyForecast> = emptyList(),
        leadDays: Double = 0.5,
    ): DailyForecast {
        // Whole-day totals; [DaySummary] later replaces this with the 07–22 h calibration where hours exist.
        val totals = rainModels.mapNotNull { it.precipitationSumMm }
        val calibrated = RainCalibration.daily(totals, leadDays)
        val condition: WeatherCondition
        val probability: Int
        if (calibrated != null) {
            val wet = RainCalibration.isRain(calibrated)
            condition = if (wet) {
                wetKind(
                    rainModels.map { it.condition },
                    RainCalibration.intensity(RainCalibration.median(totals), RainCalibration.RAIN_DAY_MM, RainCalibration.HEAVY_DAY_MM),
                )
            } else {
                condition(e.map { Weighted(it.v.condition, it.w) }, wet = false)
            }
            probability = RainCalibration.percent(calibrated)
        } else {
            val wetShare = share(e) { (it.precipitationSumMm ?: 0.0) >= WET_DAY_MM }
            condition = condition(e.map { Weighted(it.v.condition, it.w) }, wetShare >= WET_AGREEMENT)
            probability = probability(wetShare, mean(e) { it.precipitationProbability?.toDouble() })
        }
        return DailyForecast(
            date = date,
            minC = mean(e) { it.minC }!!,
            maxC = mean(e) { it.maxC }!!,
            condition = condition,
            precipitationProbability = probability,
            precipitationSumMm = if (totals.size >= RainCalibration.MIN_MODELS) totals.average() else mean(e) { it.precipitationSumMm },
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

    /**
     * The kind of precipitation once an hour or day is known to be wet: thunder when at least half
     * of the wet rain models say so, snow or sleet when most do, otherwise [intensity] (light rain,
     * rain or heavy rain, from the amount).
     */
    internal fun wetKind(conditions: List<WeatherCondition>, intensity: WeatherCondition): WeatherCondition {
        val wet = conditions.filter { it.isPrecipitation }
        val counts = wet.groupingBy { it }.eachCount()
        val top = counts.entries
            .sortedWith(compareByDescending<Map.Entry<WeatherCondition, Int>> { it.value }.thenByDescending { it.key.severity })
            .firstOrNull()?.key
        return when {
            wet.isNotEmpty() && (counts[WeatherCondition.THUNDERSTORM] ?: 0) * 2 >= wet.size -> WeatherCondition.THUNDERSTORM
            top == WeatherCondition.SNOW || top == WeatherCondition.SLEET -> top
            else -> intensity
        }
    }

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
}

/** The conditions forecast for one hour, used as "now". */
fun HourlyForecast.toCurrent() = CurrentConditions(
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
