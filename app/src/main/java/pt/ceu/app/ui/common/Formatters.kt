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
import pt.ceu.app.domain.model.WeatherModel

/** Locale of the current interface language (decimal separator, month names). */
val appLocale: Locale get() = I18n.locale

/** Formats domain values (always °C, km/h, mm, km): the app is metric. */
class UnitFormatter {
    /** "18°" */
    fun temp(celsius: Double): String = "${celsius.roundToInt()}°"

    /** Temperature difference: "4°" */
    fun tempDelta(celsiusDelta: Double): String = "${celsiusDelta.roundToInt()}°"

    val windUnitLabel: String = "km/h"

    fun windNumber(kmh: Double): String = kmh.roundToInt().toString()
    fun wind(kmh: Double): String = "${windNumber(kmh)} $windUnitLabel"

    fun precipitation(mm: Double): String = when {
        mm < 0.05 -> "0 mm"
        mm < 10 -> "${decimal(mm, 1)} mm"
        else -> "${mm.roundToInt()} mm"
    }

    fun visibility(km: Double): String = when {
        km < 1 -> "${(km * 1000).roundToInt()} m"
        km < 10 -> "${decimal(km, 1)} km"
        else -> "${km.roundToInt()} km"
    }

    companion object {
        fun decimal(value: Double, digits: Int): String = String.format(appLocale, "%.${digits}f", value)
    }
}

object TimeFormat {
    /** True = "13:00" (the app's format), false = "1:00 PM". */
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

    /** "Domingo, 21 de dezembro" / "Sunday, December 21" */
    fun weekdayTitle(date: LocalDate): String {
        val pattern = if (I18n.isEnglish) "MMMM d" else "d 'de' MMMM"
        val weekday = (if (I18n.isEnglish) longDaysEn else longDaysPt)[date.dayOfWeek.value - 1]
        return "${weekday.replaceFirstChar { it.uppercase() }}, ${DateTimeFormatter.ofPattern(pattern, appLocale).format(date)}"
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
