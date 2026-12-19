package pt.ceu.app.ui.common

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import pt.ceu.app.domain.i18n.I18n
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.DistanceUnit
import pt.ceu.app.domain.model.PrecipitationUnit
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.domain.util.Units

/** Locale of the current interface language (decimal separator, month names). */
val appLocale: Locale get() = I18n.locale

/** Formats domain values (always °C, km/h, mm, hPa, km) in the units chosen by the user. */
class UnitFormatter(
    private val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    private val windUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    private val precipitationUnit: PrecipitationUnit = PrecipitationUnit.MM,
    private val distanceUnit: DistanceUnit = DistanceUnit.KM,
) {
    fun tempValue(celsius: Double): Double =
        if (temperatureUnit == TemperatureUnit.FAHRENHEIT) Units.celsiusToFahrenheit(celsius) else celsius

    /** "18°" */
    fun temp(celsius: Double): String = "${tempValue(celsius).roundToInt()}°"

    /** Temperature difference (without the Fahrenheit offset): "4°" */
    fun tempDelta(celsiusDelta: Double): String {
        val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) celsiusDelta * 9.0 / 5.0 else celsiusDelta
        return "${v.roundToInt()}°"
    }

    fun windValue(kmh: Double): Double = when (windUnit) {
        WindSpeedUnit.KMH -> kmh
        WindSpeedUnit.MS -> Units.kmhToMs(kmh)
        WindSpeedUnit.MPH -> Units.kmhToMph(kmh)
        WindSpeedUnit.KNOTS -> Units.kmhToKnots(kmh)
        WindSpeedUnit.BEAUFORT -> Units.kmhToBeaufort(kmh).toDouble()
    }

    val windUnitLabel: String = when (windUnit) {
        WindSpeedUnit.KMH -> "km/h"
        WindSpeedUnit.MS -> "m/s"
        WindSpeedUnit.MPH -> "mph"
        WindSpeedUnit.KNOTS -> tr("nós", "kn")
        WindSpeedUnit.BEAUFORT -> "Bft"
    }

    fun windNumber(kmh: Double): String = windValue(kmh).roundToInt().toString()
    fun wind(kmh: Double): String = "${windNumber(kmh)} $windUnitLabel"

    fun precipitation(mm: Double): String = when (precipitationUnit) {
        PrecipitationUnit.MM -> when {
            mm < 0.05 -> "0 mm"
            mm < 10 -> "${decimal(mm, 1)} mm"
            else -> "${mm.roundToInt()} mm"
        }
        PrecipitationUnit.INCH -> {
            val inches = Units.mmToInches(mm)
            if (inches < 0.005) "0 in" else "${decimal(inches, 2)} in"
        }
    }

    fun visibility(km: Double): String = when (distanceUnit) {
        DistanceUnit.KM -> when {
            km < 1 -> "${(km * 1000).roundToInt()} m"
            km < 10 -> "${decimal(km, 1)} km"
            else -> "${km.roundToInt()} km"
        }
        DistanceUnit.MILE -> {
            val mi = Units.kmToMiles(km)
            if (mi < 10) "${decimal(mi, 1)} mi" else "${mi.roundToInt()} mi"
        }
    }

    companion object {
        fun decimal(value: Double, digits: Int): String = String.format(appLocale, "%.${digits}f", value)

        fun from(p: UserPreferences) = UnitFormatter(p.temperatureUnit, p.windSpeedUnit, p.precipitationUnit, p.distanceUnit)
    }
}

object TimeFormat {
    /** Set from the preferences; true = "13:00", false = "1:00 PM". */
    @Volatile
    var use24h: Boolean = true

    private val hourFmt = DateTimeFormatter.ofPattern("HH")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val time12Fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val hour12Fmt = DateTimeFormatter.ofPattern("h a", Locale.US)
    private val shortDaysPt = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    private val shortDaysEn = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val longDaysPt = listOf(
        "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado", "domingo",
    )
    private val longDaysEn = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    fun hour(instant: Instant, zone: ZoneId): String = (if (use24h) hourFmt else hour12Fmt).format(instant.atZone(zone))
    fun time(instant: Instant, zone: ZoneId): String = (if (use24h) timeFmt else time12Fmt).format(instant.atZone(zone))

    /** Short label for hour columns: "13:00" or "1 PM". */
    fun hourLabel(instant: Instant, zone: ZoneId): String = (if (use24h) timeFmt else hour12Fmt).format(instant.atZone(zone))

    fun shortDay(date: LocalDate, today: LocalDate): String =
        if (date == today) tr("Hoje", "Today")
        else (if (I18n.isEnglish) shortDaysEn else shortDaysPt)[date.dayOfWeek.value - 1]

    /** Lower-case in Portuguese ("amanhã"), capitalised in English ("Tomorrow"), as each language writes it mid-sentence. */
    fun longDay(date: LocalDate, today: LocalDate): String = when (date) {
        today -> tr("hoje", "today")
        today.plusDays(1) -> tr("amanhã", "tomorrow")
        else -> (if (I18n.isEnglish) longDaysEn else longDaysPt)[date.dayOfWeek.value - 1]
    }

    /** "Hoje, 20 de novembro" / "Today, November 20" */
    fun dayTitle(date: LocalDate, today: LocalDate): String {
        val pattern = if (I18n.isEnglish) "MMMM d" else "d 'de' MMMM"
        val dayMonth = DateTimeFormatter.ofPattern(pattern, appLocale).format(date)
        return "${longDay(date, today).replaceFirstChar { it.uppercase() }}, $dayMonth"
    }

    fun updatedAgo(fetchedAt: Instant, now: Instant): String {
        val minutes = Duration.between(fetchedAt, now).toMinutes().coerceAtLeast(0)
        return when {
            minutes < 1 -> tr("Atualizado agora", "Updated just now")
            minutes < 60 -> tr("Atualizado há $minutes min", "Updated $minutes min ago")
            minutes < 24 * 60 -> tr("Atualizado há ${minutes / 60} h", "Updated ${minutes / 60} h ago")
            else -> tr("Atualizado há ${minutes / (24 * 60)} d", "Updated ${minutes / (24 * 60)} d ago")
        }
    }
}

/** Stable key of a model (source + id). */
val WeatherModel.key: String get() = "${source.name}:$id"

/** Name including the site: "Open-Meteo Combinado". */
val WeatherModel.fullLabel: String
    get() = if (displayName.equals(source.displayName, ignoreCase = true)) displayName else "${source.displayName} $displayName"
