package pt.ceu.app.domain.util

import pt.ceu.app.domain.i18n.I18n
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Unit conversions and simple meteorological formulas. */
object Units {
    fun kelvinToCelsius(k: Double): Double = k - 273.15
    fun msToKmh(ms: Double): Double = ms * 3.6
    fun kmhToMs(kmh: Double): Double = kmh / 3.6
    fun kmhToKnots(kmh: Double): Double = kmh / 1.852
    fun metersToMm(m: Double): Double = m * 1000.0
    fun paToHpa(pa: Double): Double = pa / 100.0
    fun celsiusToFahrenheit(c: Double): Double = c * 9.0 / 5.0 + 32.0
    fun fahrenheitToCelsius(f: Double): Double = (f - 32.0) * 5.0 / 9.0

    /**
     * Converts a Windy value to the app's units, based on the unit the response itself
     * reports (the "units" field). Unknown units are left unchanged.
     */
    fun fromWindyUnit(value: Double, unit: String?): Double = when (unit?.trim()) {
        "K" -> kelvinToCelsius(value)
        "m*s-1", "m/s", "m s-1" -> msToKmh(value)
        "m" -> metersToMm(value)
        "Pa" -> paToHpa(value)
        else -> value
    }

    /** Speed from the u (east) and v (north) components, in the same unit. */
    fun windSpeed(u: Double, v: Double): Double = hypot(u, v)

    /**
     * Meteorological direction (where it blows from), 0° = north, 90° = east.
     * A northerly wind has a negative v (it blows southwards).
     */
    fun windDirection(u: Double, v: Double): Double {
        val deg = Math.toDegrees(atan2(-u, -v))
        return (deg + 360.0) % 360.0
    }

    /** Dew point using the Magnus formula. */
    fun dewPoint(tempC: Double, relativeHumidity: Double): Double {
        val a = 17.62
        val b = 243.12
        val rh = relativeHumidity.coerceIn(1.0, 100.0)
        val gamma = ln(rh / 100.0) + a * tempC / (b + tempC)
        return b * gamma / (a - gamma)
    }

    /** Relative humidity from temperature and dew point (Magnus). */
    fun relativeHumidity(tempC: Double, dewPointC: Double): Double {
        val a = 17.62
        val b = 243.12
        return (100.0 * exp(a * dewPointC / (b + dewPointC)) / exp(a * tempC / (b + tempC))).coerceIn(0.0, 100.0)
    }

    /** Wind chill (Canadian/NWS formula), valid for T ≤ 10 °C and wind > 4.8 km/h. */
    fun windChill(tempC: Double, windKmh: Double): Double {
        val v = windKmh.pow(0.16)
        return 13.12 + 0.6215 * tempC - 11.37 * v + 0.3965 * tempC * v
    }

    /** Heat index (Rothfusz regression, NWS), valid for T ≥ 27 °C and RH ≥ 40 %. */
    fun heatIndex(tempC: Double, relativeHumidity: Double): Double {
        val t = celsiusToFahrenheit(tempC)
        val r = relativeHumidity
        val hi = -42.379 + 2.04901523 * t + 10.14333127 * r - 0.22475541 * t * r -
            0.00683783 * t * t - 0.05481717 * r * r + 0.00122874 * t * t * r +
            0.00085282 * t * r * r - 0.00000199 * t * t * r * r
        return fahrenheitToCelsius(hi)
    }

    /** Feels-like temperature for sources that do not provide it. */
    fun apparentTemperature(tempC: Double, relativeHumidity: Double?, windKmh: Double?): Double = when {
        tempC <= 10.0 && windKmh != null && windKmh > 4.8 -> windChill(tempC, windKmh)
        tempC >= 27.0 && relativeHumidity != null && relativeHumidity >= 40.0 -> heatIndex(tempC, relativeHumidity)
        else -> tempC
    }

    private val compassPointsPt = listOf(
        "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
        "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO",
    )
    private val compassPointsEn = listOf(
        "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
        "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW",
    )

    /** Compass point in the interface language (Portuguese uses O = oeste for west). */
    fun compassPoint(degrees: Double): String {
        val index = (((degrees % 360 + 360) % 360) / 22.5).roundToInt() % 16
        return (if (I18n.isEnglish) compassPointsEn else compassPointsPt)[index]
    }
}
