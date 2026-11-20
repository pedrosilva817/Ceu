package pt.ceu.app.ui.common

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.domain.util.Units

val PT_PT: Locale = Locale.forLanguageTag("pt-PT")

/** Formata valores do domínio (sempre °C, km/h, mm, hPa) nas unidades escolhidas pelo utilizador. */
class UnitFormatter(
    private val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    private val windUnit: WindSpeedUnit = WindSpeedUnit.KMH,
) {
    fun tempValue(celsius: Double): Double =
        if (temperatureUnit == TemperatureUnit.FAHRENHEIT) Units.celsiusToFahrenheit(celsius) else celsius

    /** "18°" */
    fun temp(celsius: Double): String = "${tempValue(celsius).roundToInt()}°"

    /** Variação de temperatura (sem offset do Fahrenheit): "4°" */
    fun tempDelta(celsiusDelta: Double): String {
        val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) celsiusDelta * 9.0 / 5.0 else celsiusDelta
        return "${v.roundToInt()}°"
    }

    fun windValue(kmh: Double): Double = when (windUnit) {
        WindSpeedUnit.KMH -> kmh
        WindSpeedUnit.MS -> Units.kmhToMs(kmh)
        WindSpeedUnit.KNOTS -> Units.kmhToKnots(kmh)
    }

    val windUnitLabel: String = when (windUnit) {
        WindSpeedUnit.KMH -> "km/h"
        WindSpeedUnit.MS -> "m/s"
        WindSpeedUnit.KNOTS -> "nós"
    }

    fun windNumber(kmh: Double): String = windValue(kmh).roundToInt().toString()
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
        fun decimal(value: Double, digits: Int): String = String.format(PT_PT, "%.${digits}f", value)
    }
}

object TimeFormat {
    private val hourFmt = DateTimeFormatter.ofPattern("HH", PT_PT)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", PT_PT)
    private val shortDays = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    private val longDays = listOf(
        "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado", "domingo",
    )

    fun hour(instant: Instant, zone: ZoneId): String = hourFmt.format(instant.atZone(zone))
    fun time(instant: Instant, zone: ZoneId): String = timeFmt.format(instant.atZone(zone))

    fun shortDay(date: LocalDate, today: LocalDate): String =
        if (date == today) "Hoje" else shortDays[date.dayOfWeek.value - 1]

    fun longDay(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "hoje"
        today.plusDays(1) -> "amanhã"
        else -> longDays[date.dayOfWeek.value - 1]
    }

    private val dayMonthFmt = DateTimeFormatter.ofPattern("d 'de' MMMM", PT_PT)

    /** "Hoje, 20 de novembro", "Amanhã, 21 de novembro", "Domingo, 22 de novembro" */
    fun dayTitle(date: LocalDate, today: LocalDate): String =
        "${longDay(date, today).replaceFirstChar { it.uppercase() }}, ${dayMonthFmt.format(date)}"

    fun updatedAgo(fetchedAt: Instant, now: Instant): String {
        val minutes = Duration.between(fetchedAt, now).toMinutes().coerceAtLeast(0)
        return when {
            minutes < 1 -> "Atualizado agora"
            minutes < 60 -> "Atualizado há $minutes min"
            minutes < 24 * 60 -> "Atualizado há ${minutes / 60} h"
            else -> "Atualizado há ${minutes / (24 * 60)} d"
        }
    }
}

/** Chave estável de um modelo (fonte + id). */
val WeatherModel.key: String get() = "${source.name}:$id"

/** Nome com o site: "Open-Meteo ECMWF IFS", "Windy GFS", "IPMA". */
val WeatherModel.fullLabel: String
    get() = if (displayName.equals(source.displayName, ignoreCase = true)) displayName else "${source.displayName} $displayName"
