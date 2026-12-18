package pt.ceu.app.domain.util

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Chance of rain calibrated against what was actually observed.
 *
 * Fitted (logistic regression) on 13 months (Nov 2025 – Dec 2026) of day-0 to day-6 forecasts from
 * the [MODELS] at Porto airport (LPPR, ~10 km from Vila do Conde), against the airport's METAR
 * reports. Inputs: the share of models that predict rain, their median amount and the lead time.
 * Result on months left out of the fit: Brier skill 0.42 (hourly) and 0.55 (daily); when the
 * chance is 80 %, it rained ~85 % of the time.
 *
 * Météo-France (AROME/ARPEGE) is left out on purpose: on the Portuguese coast its rain is nearly
 * always 0 mm (the edge of the AROME domain), it caught only 6 % of the rainy hours.
 */
object RainCalibration {

    /** Models whose rain is used, equal weight (all scored about the same individually). */
    val MODELS = listOf("ecmwf_ifs", "icon_seamless", "ukmo_seamless", "gfs_seamless", "gem_seamless", "jma_seamless")

    /** Fewer models than this for an hour or day → the calibration does not apply. */
    const val MIN_MODELS = 4

    /** The icon shows rain from this chance on (in %, as shown), so the icon and the percentage always agree. */
    const val RAIN_FROM_PCT = 60

    /** A chance as the whole percentage shown on screen. */
    fun percent(chance: Double): Int = (chance * 100).roundToInt().coerceIn(0, 100)

    fun isRain(chance: Double): Boolean = percent(chance) >= RAIN_FROM_PCT

    /** An hour where a model has at least this much (mm) counts as a "wet" vote. */
    const val WET_HOUR_MM = 0.1

    /** A day (07–22 h) where a model has at least this much (mm) counts as a "wet" vote. */
    const val WET_DAY_MM = 1.0

    /** Below this median (mm/h), a rainy hour is drizzle. */
    const val DRIZZLE_HOUR_MM = 0.3

    /** Below this median (mm over 07–22 h), a rainy day is drizzle. */
    const val DRIZZLE_DAY_MM = 3.0

    // Coefficients for [1, k, ln(m + 0.1), lead, k·lead, k·ln(m + 0.1), k²]
    // (k = share of wet votes, m = median mm, lead = days ahead).
    private val HOURLY = doubleArrayOf(-7.8436, 18.273, -1.5206, 0.0908, -0.1959, 2.6036, -9.3879)
    private val DAILY = doubleArrayOf(0.2227, 0.5479, 1.451, 0.0962, -0.353, -0.7332, 1.2189)

    /** Hourly chance (0–1) from each model's mm for that hour. Null with too few models. */
    fun hourly(amountsMm: List<Double>, leadDays: Double): Double? =
        chance(HOURLY, amountsMm, WET_HOUR_MM, leadDays)

    /** Daily chance (0–1) from each model's total mm for 07–22 h. Null with too few models. */
    fun daily(totalsMm: List<Double>, leadDays: Double): Double? =
        chance(DAILY, totalsMm, WET_DAY_MM, leadDays)

    fun median(values: List<Double>): Double {
        val s = values.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    private fun chance(c: DoubleArray, amounts: List<Double>, wetMm: Double, leadDays: Double): Double? {
        if (amounts.size < MIN_MODELS) return null
        val k = amounts.count { it >= wetMm }.toDouble() / amounts.size
        if (k == 0.0) return if (c === HOURLY) 0.01 else 0.04 // no model wet: rain was rare (1–6 %)
        val lm = ln(median(amounts) + 0.1)
        val lead = leadDays.coerceIn(0.0, 7.0)
        val z = c[0] + c[1] * k + c[2] * lm + c[3] * lead + c[4] * k * lead + c[5] * k * lm + c[6] * k * k
        return 1 / (1 + exp(-z))
    }
}
