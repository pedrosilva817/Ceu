package pt.ceu.app.ui.main

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import pt.ceu.app.domain.i18n.I18n
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.model.WeatherWarning
import pt.ceu.app.domain.util.DaySummary
import pt.ceu.app.domain.util.toCurrent
import pt.ceu.app.ui.common.SkyUi
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.appLocale
import pt.ceu.app.ui.common.skyKindOf

/**
 * Converts a [Forecast] into the main screen state, in plain words for anyone to read at a glance.
 * No Android: testable on the JVM.
 */
class ForecastUiMapper(
    private val fmt: UnitFormatter,
    private val now: Instant,
) {

    fun map(@Suppress("UNUSED_PARAMETER") location: SavedLocation, cached: Forecast, sourceLabel: String): ForecastUi {
        // Data fetched a while ago: "now" is the forecast for the current hour, not the hour of the download.
        val forecast = if (Duration.between(cached.fetchedAt, now) > Duration.ofMinutes(90)) {
            upcoming(cached).firstOrNull()?.let { cached.copy(current = it.toCurrent()) } ?: cached
        } else {
            cached
        }
        val zone = forecast.timeZone
        val today = now.atZone(zone).toLocalDate()
        val todayDaily = forecast.daily.firstOrNull { it.date == today }
        val cur = forecast.current

        return ForecastUi(
            header = HeaderUi(
                temperature = fmt.temp(cur.temperatureC),
                condition = cur.condition,
                isDay = cur.isDay,
                conditionLabel = cur.condition.label,
                highLow = todayDaily?.let { highLow(it) }.orEmpty(),
                wind = cur.windSpeedKmh?.let { windWords(it, cur.windDirectionDeg) },
                dateLabel = TimeFormat.weekdayTitle(today),
            ),
            sky = SkyUi(skyKindOf(cur.condition, cur.isDay), cur.condition, cur.isDay),
            warnings = warningGroups(forecast.warnings.filter { it.end.isAfter(now) }.map { warning(it, zone, today) }),
            today = TodayUi(summary(forecast, todayDaily, zone), periods(forecast, zone)),
            hours = strip(forecast, zone, today),
            days = forecast.daily.filter { !it.date.isBefore(today) }.map { day(forecast, it, today) },
            sourceLabel = sourceLabel,
            updatedLabel = TimeFormat.updatedAgo(forecast.fetchedAt, now),
            localTime = TimeFormat.time(now, zone),
        )
    }

    private fun highLow(d: DailyForecast) =
        tr("Máx. ${fmt.temp(d.maxC)} · Mín. ${fmt.temp(d.minC)}", "High ${fmt.temp(d.maxC)} · Low ${fmt.temp(d.minC)}")

    /** Hours from the current one on: a cached forecast fetched hours ago must not start in the past. */
    private fun upcoming(forecast: Forecast) = forecast.hourly.filter { it.time.plus(Duration.ofHours(1)).isAfter(now) }

    /** "Chuva 80%" when rain is worth mentioning (20% or more). */
    private fun rain(chance: Int?): String? =
        chance?.takeIf { it >= 20 }?.roundedChance()?.let { tr("Chuva $it%", "Rain $it%") }

    // ---------- Warnings ----------

    /** One per colour, so several warnings of the same colour do not fill the screen. */
    private fun warningGroups(warnings: List<WarningUi>): List<WarningGroupUi> =
        warnings.groupBy { it.level }.toSortedMap(reverseOrder()).map { (level, group) ->
            val kinds = group.map { it.what }.distinct()
            val title = when (kinds.size) {
                1 -> group.first().title
                2 -> tr("${group.first().title} e ${kinds[1]}", "${group.first().title} and ${kinds[1]}")
                else -> when (level) {
                    WarningLevel.YELLOW -> tr("${kinds.size} avisos amarelos", "${kinds.size} yellow warnings")
                    WarningLevel.ORANGE -> tr("${kinds.size} avisos laranja", "${kinds.size} orange warnings")
                    WarningLevel.RED -> tr("${kinds.size} avisos vermelhos", "${kinds.size} red warnings")
                }
            }
            WarningGroupUi(level, title, group)
        }

    internal fun warning(w: WeatherWarning, zone: ZoneId, today: LocalDate): WarningUi {
        val level = when (w.level) {
            WarningLevel.YELLOW -> tr("amarelo", "Yellow")
            WarningLevel.ORANGE -> tr("laranja", "Orange")
            WarningLevel.RED -> tr("vermelho", "Red")
        }
        val what = warningType(w.type)
        val title = tr("Aviso $level de $what", "$level warning for $what")
        val period = if (w.start.isAfter(now)) {
            val sameDay = w.start.atZone(zone).toLocalDate() == w.end.atZone(zone).toLocalDate()
            val end = if (sameDay) tr("às ${TimeFormat.time(w.end, zone)}", TimeFormat.time(w.end, zone)) else whenWords(w.end, zone, today)
            tr("De ${whenWords(w.start, zone, today)} até $end", "From ${whenWords(w.start, zone, today)} until $end")
        } else {
            tr("Até ${whenWords(w.end, zone, today)}", "Until ${whenWords(w.end, zone, today)}")
        }
        return WarningUi(w.level, what, title, period, w.text.takeIf { it.isNotBlank() })
    }

    /** IPMA's warning types, as anyone would say them. */
    private fun warningType(type: String): String = when (type.lowercase(java.util.Locale.ROOT)) {
        "precipitação" -> tr("chuva", "rain")
        "vento" -> tr("vento", "wind")
        "agitação marítima" -> tr("mar agitado", "rough sea")
        "nevoeiro" -> tr("nevoeiro", "fog")
        "tempo frio" -> tr("frio", "cold")
        "tempo quente" -> tr("calor", "heat")
        "neve" -> tr("neve", "snow")
        "trovoada" -> tr("trovoada", "thunderstorms")
        else -> type.lowercase(appLocale)
    }

    /** "hoje às 18:00", "amanhã às 06:00", "terça-feira às 09:00" */
    private fun whenWords(t: Instant, zone: ZoneId, today: LocalDate): String {
        val date = t.atZone(zone).toLocalDate()
        val time = TimeFormat.time(t, zone)
        return tr("${TimeFormat.longDay(date, today)} às $time", "${TimeFormat.longDay(date, today)} at $time")
    }

    // ---------- Today ----------

    /** One or two short sentences about the next 12 hours: rain first, then wind, cold, heat or sun. */
    internal fun summary(forecast: Forecast, todayDaily: DailyForecast?, zone: ZoneId): String {
        val next = upcoming(forecast).filter { it.time.isBefore(now.plus(Duration.ofHours(12))) }
        val parts = mutableListOf<String>()
        fun wet(h: HourlyForecast) = h.condition.isPrecipitation || (h.precipitationProbability ?: 0) >= 60

        val firstWet = next.firstOrNull(::wet)
        when {
            next.any { it.condition == WeatherCondition.THUNDERSTORM } ->
                parts += tr("Pode haver trovoada. Leve guarda-chuva.", "Thunderstorms are possible. Take an umbrella.")
            firstWet != null && !firstWet.time.isAfter(now) -> {
                val stop = next.indexOfFirst { !wet(it) }
                parts += if (stop > 0) {
                    tr("Chuva até por volta das ${TimeFormat.time(next[stop].time, zone)}.", "Rain until about ${TimeFormat.time(next[stop].time, zone)}.")
                } else {
                    tr("Chuva nas próximas horas.", "Rain in the next few hours.")
                }
                parts += tr("Leve guarda-chuva.", "Take an umbrella.")
            }
            firstWet != null -> {
                parts += tr("Chuva a partir das ${TimeFormat.time(firstWet.time, zone)}.", "Rain from ${TimeFormat.time(firstWet.time, zone)}.")
                parts += tr("Leve guarda-chuva.", "Take an umbrella.")
            }
            next.any { (it.precipitationProbability ?: 0) >= 30 } ->
                parts += tr("Pode chover. Leve guarda-chuva por precaução.", "It may rain. Take an umbrella just in case.")
            else -> parts += tr("Sem chuva prevista.", "No rain expected.")
        }

        val windy = (todayDaily?.windClass ?: 0) >= 3 || next.any { (it.windSpeedKmh ?: 0.0) >= 40 }
        if (windy) parts += tr("Vento forte.", "Strong wind.")

        val coldest = next.minOfOrNull { it.temperatureC }
        val hottest = next.maxOfOrNull { it.temperatureC }
        when {
            coldest != null && coldest <= 3 -> parts += tr("Muito frio: agasalhe-se bem.", "Very cold: wrap up warm.")
            hottest != null && hottest >= 32 -> parts += tr("Muito calor: beba água e evite o sol forte.", "Very hot: drink water and keep out of the strong sun.")
            (todayDaily?.uvIndexMax ?: 0.0) >= 7 && now.atZone(zone).hour < 17 ->
                parts += tr("Sol forte: use chapéu e protetor solar.", "Strong sun: wear a hat and sunscreen.")
        }
        return parts.joinToString(" ")
    }

    private enum class Part(val startHour: Int, val endHour: Int) {
        MORNING(7, 12),
        AFTERNOON(12, 19),
        /** To 07:00 the next day. */
        NIGHT(19, 31),
    }

    /** The next three parts of the day that have forecast hours, starting with the current one. */
    internal fun periods(forecast: Forecast, zone: ZoneId): List<PeriodUi> {
        val hours = upcoming(forecast)
        val local = now.atZone(zone)
        val today = local.toLocalDate()
        var date = if (local.hour < Part.MORNING.startHour) today.minusDays(1) else today
        var part = when (local.hour) {
            in 7..11 -> Part.MORNING
            in 12..18 -> Part.AFTERNOON
            else -> Part.NIGHT
        }
        val periods = mutableListOf<PeriodUi>()
        repeat(6) {
            if (periods.size == 3) return periods
            val start = date.atStartOfDay(zone).plusHours(part.startHour.toLong()).toInstant()
            val end = date.atStartOfDay(zone).plusHours(part.endHour.toLong()).toInstant()
            val inPart = hours.filter { !it.time.isBefore(start) && it.time.isBefore(end) }
                // The hour under way counts too.
                .ifEmpty { hours.filter { it.time.isBefore(end) && it.time.plus(Duration.ofHours(it.stepHours.toLong())).isAfter(start) } }
            if (inPart.isNotEmpty()) periods += period(part, date, today, inPart)
            if (part == Part.NIGHT) date = date.plusDays(1)
            part = Part.entries[(part.ordinal + 1) % Part.entries.size]
        }
        return periods
    }

    private fun period(part: Part, date: LocalDate, today: LocalDate, hours: List<HourlyForecast>): PeriodUi {
        val label = when {
            part == Part.NIGHT && !date.isAfter(today) -> tr("Esta noite", "Tonight")
            date == today -> if (part == Part.MORNING) tr("Esta manhã", "This morning") else tr("Esta tarde", "This afternoon")
            date == today.plusDays(1) -> when (part) {
                Part.MORNING -> tr("Amanhã de manhã", "Tomorrow morning")
                Part.AFTERNOON -> tr("Amanhã à tarde", "Tomorrow afternoon")
                Part.NIGHT -> tr("Amanhã à noite", "Tomorrow night")
            }
            else -> TimeFormat.longDay(date, today).replaceFirstChar { it.uppercase() }
        }
        val condition = DaySummary.condition(hours)
        // Afternoons are about how warm it gets, nights about how cold; mornings in between.
        val temperature = when (part) {
            Part.MORNING -> hours.map { it.temperatureC }.average()
            Part.AFTERNOON -> hours.maxOf { it.temperatureC }
            Part.NIGHT -> hours.minOf { it.temperatureC }
        }
        val chance = hours.mapNotNull { it.precipitationProbability }.maxOrNull()
        val rain = rain(chance)
        return PeriodUi(
            label = label,
            condition = condition,
            isDay = part != Part.NIGHT,
            temperature = fmt.temp(temperature),
            rain = rain,
            contentDescription = listOfNotNull(label, condition.label, fmt.temp(temperature), rain).joinToString(", "),
        )
    }

    // ---------- Hour strip ----------

    /** The next 48 hours; the first is "Agora", and the first hour of each new day says which day it is. */
    private fun strip(forecast: Forecast, zone: ZoneId, today: LocalDate): List<HourUi> {
        val end = now.plus(Duration.ofHours(48))
        var lastDate = now.atZone(zone).toLocalDate()
        return upcoming(forecast).filter { it.time.isBefore(end) }.mapIndexed { i, h ->
            val date = h.time.atZone(zone).toLocalDate()
            val newDay = date != lastDate
            lastDate = date
            val ui = hour(h, zone)
            when {
                i == 0 -> ui.copy(time = tr("Agora", "Now"), contentDescription = tr("Agora", "Now") + ui.contentDescription.removePrefix(ui.time))
                newDay -> {
                    val day = TimeFormat.longDay(date, today).replaceFirstChar { it.uppercase() }
                    ui.copy(dayLabel = day, contentDescription = "$day, ${ui.contentDescription}")
                }
                else -> ui
            }
        }
    }

    // ---------- Wind ----------

    /** "Vento 20 km/h de noroeste" */
    private fun windWords(kmh: Double, fromDeg: Double?): String {
        val from = fromDeg?.let { direction(it) }
        return if (from == null) tr("Vento ${fmt.wind(kmh)}", "Wind ${fmt.wind(kmh)}")
        else tr("Vento ${fmt.wind(kmh)} de $from", "Wind ${fmt.wind(kmh)} from the $from")
    }

    /** Where the wind comes from, in words: "norte", "sudoeste"… */
    private fun direction(deg: Double): String {
        val pt = listOf("norte", "nordeste", "leste", "sudeste", "sul", "sudoeste", "oeste", "noroeste")
        val en = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")
        val i = (((deg % 360) + 360) % 360 / 45.0).roundToInt() % 8
        return tr(pt[i], en[i])
    }

    // ---------- Days ----------

    internal fun day(forecast: Forecast, d: DailyForecast, today: LocalDate): DayUi {
        val name = when (d.date) {
            today -> tr("Hoje", "Today")
            today.plusDays(1) -> tr("Amanhã", "Tomorrow")
            else -> TimeFormat.longDay(d.date, today).replaceFirstChar { it.uppercase() }
        }
        val date = DateTimeFormatter.ofPattern(if (I18n.isEnglish) "MMMM d" else "d 'de' MMMM", appLocale).format(d.date)
        val rain = rain(d.precipitationProbability)
        val wind = d.windSpeedMaxKmh?.let { tr("Vento até ${fmt.wind(it)}", "Wind up to ${fmt.wind(it)}") }
            ?: when (d.windClass) {
                1 -> tr("Vento fraco", "Light wind")
                2 -> tr("Vento moderado", "Moderate wind")
                3 -> tr("Vento forte", "Strong wind")
                4 -> tr("Vento muito forte", "Very strong wind")
                else -> null
            }
        val windStrong = (d.windClass ?: 0) >= 3 || (d.windSpeedMaxKmh ?: 0.0) >= 40
        val notes = buildList {
            if ((d.uvIndexMax ?: 0.0) >= 7) add(tr("Sol forte", "Strong sun"))
        }
        val shortName = when (d.date) {
            today, today.plusDays(1) -> name
            else -> name.substringBefore("-feira")
        }
        return DayUi(
            name = name,
            shortName = shortName,
            shortDate = DateTimeFormatter.ofPattern(if (I18n.isEnglish) "MMM d" else "d MMM", appLocale).format(d.date),
            date = date,
            condition = d.condition,
            conditionLabel = d.condition.label,
            max = fmt.temp(d.maxC),
            min = fmt.temp(d.minC),
            rain = rain,
            wind = wind,
            windStrong = windStrong,
            notes = notes,
            isToday = d.date == today,
            contentDescription = (listOf("$name, $date", d.condition.label, highLow(d)) + listOfNotNull(rain, wind) + notes).joinToString(", "),
            detail = dayDetail(forecast, d, today),
        )
    }

    private fun dayDetail(forecast: Forecast, d: DailyForecast, today: LocalDate): DayDetailUi {
        val zone = forecast.timeZone
        val hours = forecast.hourly
            .filter { it.time.atZone(zone).toLocalDate() == d.date }
            .filter { it.time.plus(Duration.ofHours(it.stepHours.toLong())).isAfter(now) }
        val sun = listOfNotNull(
            d.sunrise?.let { tr("Nascer do sol ${TimeFormat.time(it, zone)}", "Sunrise ${TimeFormat.time(it, zone)}") },
            d.sunset?.let { tr("Pôr do sol ${TimeFormat.time(it, zone)}", "Sunset ${TimeFormat.time(it, zone)}") },
        ).joinToString(" · ").ifEmpty { null }
        return DayDetailUi(
            title = TimeFormat.dayTitle(d.date, today),
            summary = "${d.condition.label} · ${highLow(d)}",
            sun = sun,
            hours = hours.map { hour(it, zone) },
        )
    }

    private fun hour(h: HourlyForecast, zone: ZoneId): HourUi {
        val time = TimeFormat.time(h.time, zone)
        val temperature = fmt.temp(h.temperatureC)
        val rain = rain(h.precipitationProbability)
        val wind = h.windSpeedKmh?.let { windWords(it, h.windDirectionDeg) }
        return HourUi(
            time = time,
            condition = h.condition,
            isDay = h.isDay,
            temperature = temperature,
            rain = rain,
            wind = wind,
            windSpeed = h.windSpeedKmh?.let { fmt.windNumber(it) },
            windFromDeg = h.windDirectionDeg?.toFloat(),
            contentDescription = listOfNotNull(time, h.condition.label, temperature, rain, wind).joinToString(", "),
        )
    }
}

/** Rounds IPMA's chance to what people say: "90%" rather than "92%". */
internal fun Int.roundedChance(): Int = ((this / 10.0).roundToInt() * 10).coerceIn(0, 100)
