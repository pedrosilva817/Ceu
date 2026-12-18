package pt.ceu.app.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Sunrise and sunset from the sunrise equation (~1–2 min accuracy at mid latitudes).
 * Used for sources that do not return them (Windy) and to decide day/night.
 */
object SunCalculator {

    data class SunTimes(
        val sunrise: Instant?,
        val sunset: Instant?,
        /** Only relevant when there is no sunrise/sunset: true = sun always above the horizon. */
        val polarDay: Boolean = false,
    )

    private const val J2000 = 2451545.0
    private const val UNIX_EPOCH_JD = 2440587.5
    private const val EPOCH_DAY_J2000 = 10957L // 2000-01-01

    fun sunTimes(date: LocalDate, latitude: Double, longitude: Double): SunTimes {
        val n = (date.toEpochDay() - EPOCH_DAY_J2000).toDouble()
        val jStar = n + 0.0009 - longitude / 360.0
        val m = normalize(357.5291 + 0.98560028 * jStar)
        val mRad = Math.toRadians(m)
        val center = 1.9148 * sin(mRad) + 0.02 * sin(2 * mRad) + 0.0003 * sin(3 * mRad)
        val lambdaRad = Math.toRadians(normalize(m + center + 180.0 + 102.9372))
        val jTransit = J2000 + jStar + 0.0053 * sin(mRad) - 0.0069 * sin(2 * lambdaRad)

        val sinDecl = sin(lambdaRad) * sin(Math.toRadians(23.4397))
        val cosDecl = cos(asin(sinDecl))
        val latRad = Math.toRadians(latitude)
        val cosOmega = (sin(Math.toRadians(-0.833)) - sin(latRad) * sinDecl) / (cos(latRad) * cosDecl)

        if (cosOmega < -1.0) return SunTimes(null, null, polarDay = true)
        if (cosOmega > 1.0) return SunTimes(null, null, polarDay = false)

        val omegaDeg = Math.toDegrees(acos(cosOmega))
        return SunTimes(
            sunrise = julianToInstant(jTransit - omegaDeg / 360.0),
            sunset = julianToInstant(jTransit + omegaDeg / 360.0),
        )
    }

    fun isDaylight(instant: Instant, latitude: Double, longitude: Double, zone: ZoneId): Boolean {
        val date = instant.atZone(zone).toLocalDate()
        val times = sunTimes(date, latitude, longitude)
        val rise = times.sunrise
        val set = times.sunset
        if (rise == null || set == null) return times.polarDay
        return !instant.isBefore(rise) && instant.isBefore(set)
    }

    private fun normalize(degrees: Double): Double = ((degrees % 360.0) + 360.0) % 360.0

    private fun julianToInstant(jd: Double): Instant =
        Instant.ofEpochMilli(((jd - UNIX_EPOCH_JD) * 86_400_000.0).roundToLong())
}
