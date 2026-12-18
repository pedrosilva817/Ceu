package pt.ceu.app.ui.main

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.util.Units
import pt.ceu.app.ui.common.SkyUi
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.skyKindOf

/** Converts a [Forecast] into the main screen state. No Android: testable on the JVM. */
class ForecastUiMapper(
    private val fmt: UnitFormatter,
    private val now: Instant,
    private val hourlyCount: Int = 24,
) {

    fun map(location: SavedLocation, forecast: Forecast, sourceLabel: String): ForecastUi {
        val zone = forecast.timeZone
        val today = now.atZone(zone).toLocalDate()
        val todayDaily = forecast.daily.firstOrNull { it.date == today } ?: forecast.daily.firstOrNull()
        val cur = forecast.current

        val header = HeaderUi(
            locationName = location.name,
            isDeviceLocation = location.isDeviceLocation,
            temperature = fmt.temp(cur.temperatureC),
            condition = cur.condition.label,
            highLow = todayDaily?.let { "Máx.: ${fmt.temp(it.maxC)} Mín.: ${fmt.temp(it.minC)}" }.orEmpty(),
            compactLine = "${fmt.temp(cur.temperatureC)} | ${cur.condition.label}",
        )

        return ForecastUi(
            header = header,
            sky = SkyUi(skyKindOf(cur.condition, cur.isDay), cur.condition, cur.isDay),
            hourlySummary = hourlySummary(forecast, todayDaily, zone),
            hourly = hourlyItems(forecast, zone),
            daily = dailyRows(forecast, today),
            details = details(forecast, todayDaily, zone, today),
            updatedLabel = TimeFormat.updatedAgo(forecast.fetchedAt, now),
            sourceLabel = sourceLabel,
            localTime = TimeFormat.time(now, zone),
        )
    }

    // ---------- Hourly ----------

    internal fun hourlyItems(forecast: Forecast, zone: ZoneId): List<HourlyItemUi> =
        itemsFor(forecast, forecast.hourly.take(hourlyCount), zone)

    /** Items (hours + sunrise/sunset) for a list of hours; the current hour is called "Agora" (now). */
    private fun itemsFor(forecast: Forecast, hours: List<HourlyForecast>, zone: ZoneId): List<HourlyItemUi> {
        if (hours.isEmpty()) return emptyList()
        val sunEvents = forecast.daily
            .flatMap { listOfNotNull(it.sunrise?.let { t -> t to true }, it.sunset?.let { t -> t to false }) }
            .sortedBy { it.first }

        val items = mutableListOf<HourlyItemUi>()
        hours.forEachIndexed { i, h ->
            val isNow = i == 0 && !now.isBefore(h.time) && now.isBefore(h.time.plus(Duration.ofHours(1)))
            items += hourItem(h, if (isNow) "Agora" else TimeFormat.hour(h.time, zone))
            val next = hours.getOrNull(i + 1)?.time ?: return@forEachIndexed
            val from = if (h.time.isAfter(now)) h.time else now
            sunEvents
                .filter { (t, _) -> !t.isBefore(from) && t.isBefore(next) }
                .forEach { (t, sunrise) ->
                    val label = if (sunrise) "Nascer do sol" else "Pôr do sol"
                    val time = TimeFormat.time(t, zone)
                    items += HourlyItemUi.SunEvent(time, sunrise, label, "$label às $time")
                }
        }
        return items
    }

    private fun hourItem(h: HourlyForecast, label: String): HourlyItemUi.Hour {
        val chance = h.precipitationProbability?.takeIf { it >= 20 }?.let { "${(it / 10.0).roundToInt() * 10}%" }
        val temp = fmt.temp(h.temperatureC)
        val description = buildString {
            append(if (label == "Agora") "Agora" else "$label horas")
            append(", ${h.condition.label}, $temp")
            if (chance != null) append(", $chance de probabilidade de precipitação")
        }
        return HourlyItemUi.Hour(label, h.condition, h.isDay, temp, chance, description)
    }

    internal fun hourlySummary(forecast: Forecast, todayDaily: DailyForecast?, zone: ZoneId): String {
        val upcoming = forecast.hourly.take(24)
        val nowWet = forecast.current.condition.isPrecipitation
        if (nowWet) {
            val stop = upcoming.indexOfFirst { !it.condition.isPrecipitation }
            return if (stop > 0) {
                "${forecast.current.condition.label} a terminar por volta das ${TimeFormat.time(upcoming[stop].time, zone)}."
            } else {
                "${forecast.current.condition.label} nas próximas horas."
            }
        }
        val firstWet = upcoming.firstOrNull {
            it.condition.isPrecipitation || (it.precipitationProbability ?: 0) >= 60
        }
        if (firstWet != null) {
            val label = if (firstWet.condition.isPrecipitation) firstWet.condition.label.lowercase() else "precipitação"
            return "Possibilidade de $label por volta das ${TimeFormat.time(firstWet.time, zone)}."
        }
        val maxGust = upcoming.mapNotNull { it.windGustKmh }.maxOrNull()
        if (maxGust != null && maxGust >= 50) {
            return "Rajadas de vento até ${fmt.wind(maxGust)} nas próximas horas."
        }
        val condition = todayDaily?.condition ?: forecast.current.condition
        return "${condition.label} durante o resto do dia."
    }

    // ---------- Daily ----------

    internal fun dailyRows(forecast: Forecast, today: LocalDate): List<DailyRowUi> {
        val days = forecast.daily
        if (days.isEmpty()) return emptyList()
        val weekMin = days.minOf { it.minC }
        val weekMax = days.maxOf { it.maxC }
        val span = (weekMax - weekMin).coerceAtLeast(1.0)
        fun pos(c: Double) = ((c - weekMin) / span).coerceIn(0.0, 1.0).toFloat()

        return days.map { d ->
            val chance = d.precipitationProbability?.takeIf { it >= 20 }?.let { "${(it / 10.0).roundToInt() * 10}%" }
            val label = TimeFormat.shortDay(d.date, today)
            val isToday = d.date == today
            DailyRowUi(
                dayLabel = label,
                condition = d.condition,
                precipitationChance = chance,
                min = fmt.temp(d.minC),
                max = fmt.temp(d.maxC),
                minC = d.minC,
                maxC = d.maxC,
                rangeStart = pos(d.minC),
                rangeEnd = pos(d.maxC),
                currentMarker = if (isToday) pos(forecast.current.temperatureC) else null,
                contentDescription = buildString {
                    append("${TimeFormat.longDay(d.date, today).replaceFirstChar { it.uppercase() }}, ${d.condition.label}")
                    append(", mínima ${fmt.temp(d.minC)}, máxima ${fmt.temp(d.maxC)}")
                    if (chance != null) append(", $chance de probabilidade de precipitação")
                },
                detail = dayDetail(forecast, d, today),
            )
        }
    }

    private fun dayDetail(forecast: Forecast, d: DailyForecast, today: LocalDate): DayDetailUi {
        val zone = forecast.timeZone
        val hours = forecast.hourly.filter { it.time.atZone(zone).toLocalDate() == d.date }
        val facts = buildList {
            if (d.precipitationSumMm != null || d.precipitationProbability != null) {
                val parts = listOfNotNull(
                    d.precipitationSumMm?.let(fmt::precipitation),
                    d.precipitationProbability?.let { "$it% de probabilidade" },
                )
                add("Precipitação" to parts.joinToString(" · "))
            }
            d.windSpeedMaxKmh?.let { wind ->
                add("Vento máximo" to (fmt.wind(wind) + (d.windGustMaxKmh?.let { " · rajadas ${fmt.wind(it)}" } ?: "")))
            }
            if (d.sunrise != null || d.sunset != null) {
                val parts = listOfNotNull(
                    d.sunrise?.let { "nascer ${TimeFormat.time(it, zone)}" },
                    d.sunset?.let { "pôr ${TimeFormat.time(it, zone)}" },
                )
                add("Sol" to parts.joinToString(" · ").replaceFirstChar { it.uppercase() })
            }
            d.uvIndexMax?.let { add("Índice UV máximo" to it.roundToInt().toString()) }
            d.temperatureSpreadC?.let { spread ->
                val level = when {
                    spread < 2.0 -> "Boa"
                    spread < 4.0 -> "Razoável"
                    else -> "Fraca"
                }
                val count = d.modelCount?.let { " · $it modelos" }.orEmpty()
                add("Concordância dos modelos" to "$level (diferença de ${fmt.tempDelta(spread)})$count")
            }
        }
        return DayDetailUi(
            title = TimeFormat.dayTitle(d.date, today),
            summary = "${d.condition.label} · Máx.: ${fmt.temp(d.maxC)} Mín.: ${fmt.temp(d.minC)}",
            facts = facts,
            hours = itemsFor(forecast, hours, zone),
        )
    }

    // ---------- Cards ----------

    private fun details(forecast: Forecast, todayDaily: DailyForecast?, zone: ZoneId, today: LocalDate): DetailsUi {
        val cur = forecast.current
        return DetailsUi(
            uv = cur.uvIndex?.let { uv(it, forecast, zone, today) },
            sun = sun(forecast, zone, today),
            wind = cur.windSpeedKmh?.let { speed ->
                WindUi(
                    speed = fmt.windNumber(speed),
                    unit = fmt.windUnitLabel,
                    gust = cur.windGustKmh?.let(fmt::windNumber),
                    directionDeg = cur.windDirectionDeg?.toFloat(),
                    compass = cur.windDirectionDeg?.let(Units::compassPoint),
                )
            },
            precipitation = precipitation(forecast, todayDaily),
            feelsLike = cur.apparentTemperatureC?.let { feelsLike(it, cur.temperatureC, cur.windSpeedKmh, cur.relativeHumidity) },
            humidity = cur.relativeHumidity?.let { rh ->
                HumidityUi(
                    value = "$rh%",
                    detail = cur.dewPointC?.let { "O ponto de orvalho é de ${fmt.temp(it)} neste momento." },
                )
            },
            visibility = cur.visibilityKm?.let { km ->
                VisibilityUi(
                    value = fmt.visibility(km),
                    detail = when {
                        cur.condition == WeatherCondition.FOG && km < 5 -> "O nevoeiro está a reduzir a visibilidade."
                        km >= 10 -> "Visibilidade perfeita."
                        km >= 5 -> "Boa visibilidade."
                        km >= 1 -> "Visibilidade moderada."
                        else -> "Visibilidade reduzida."
                    },
                )
            },
            pressure = cur.pressureHpa?.let { pressure(it, forecast) },
        )
    }

    private fun uv(value: Double, forecast: Forecast, zone: ZoneId, today: LocalDate): UvUi {
        val index = value.roundToInt()
        val level = when {
            index <= 2 -> "Baixo"
            index <= 5 -> "Moderado"
            index <= 7 -> "Elevado"
            index <= 10 -> "Muito elevado"
            else -> "Extremo"
        }
        val todayHours = forecast.hourly.filter { it.time.atZone(zone).toLocalDate() == today && it.uvIndex != null }
        val high = todayHours.filter { (it.uvIndex ?: 0.0) >= 3.0 }
        val advice = when {
            high.isEmpty() -> "Baixo para o resto do dia."
            index >= 3 -> "Use proteção solar até às ${TimeFormat.time(high.last().time.plus(Duration.ofHours(1)), zone)}."
            else -> "Use proteção solar a partir das ${TimeFormat.time(high.first().time, zone)}."
        }
        return UvUi(index, level, (value / 11.0).coerceIn(0.0, 1.0).toFloat(), advice)
    }

    private fun sun(forecast: Forecast, zone: ZoneId, today: LocalDate): SunUi? {
        val day = forecast.daily.firstOrNull { it.date == today } ?: return null
        val rise = day.sunrise ?: return null
        val set = day.sunset ?: return null
        val tomorrow = forecast.daily.firstOrNull { it.date == today.plusDays(1) }

        fun ofDay(t: Instant): Float {
            val local = t.atZone(zone).toLocalTime()
            return (local.toSecondOfDay() / 86_400.0).toFloat()
        }
        val (title, next, secondary) = when {
            now.isBefore(rise) -> Triple("NASCER DO SOL", rise, "Pôr do sol: ${TimeFormat.time(set, zone)}")
            now.isBefore(set) -> Triple(
                "PÔR DO SOL",
                set,
                "Nascer do sol: ${TimeFormat.time(tomorrow?.sunrise ?: rise, zone)}",
            )
            else -> Triple(
                "NASCER DO SOL",
                tomorrow?.sunrise ?: rise.plus(Duration.ofDays(1)),
                "Pôr do sol: ${TimeFormat.time(tomorrow?.sunset ?: set, zone)}",
            )
        }
        return SunUi(
            title = title,
            nextTime = TimeFormat.time(next, zone),
            secondary = secondary,
            sunriseOfDay = ofDay(rise),
            sunsetOfDay = ofDay(set),
            nowOfDay = ofDay(now),
        )
    }

    private fun precipitation(forecast: Forecast, todayDaily: DailyForecast?): PrecipitationUi? {
        val next24 = forecast.hourly
            .filter { it.time.isBefore(now.plus(Duration.ofHours(24))) }
            .mapNotNull { it.precipitationMm }
            .takeIf { it.isNotEmpty() }
            ?.sum()
        val today = todayDaily?.precipitationSumMm
        if (today == null && next24 == null) return null
        val detail = when {
            next24 == null -> "Total previsto para hoje."
            next24 < 0.05 -> "Sem precipitação prevista nas próximas 24 h."
            else -> "Prevê-se ${fmt.precipitation(next24)} nas próximas 24 h."
        }
        return if (today != null) {
            PrecipitationUi(fmt.precipitation(today), "Hoje", detail)
        } else {
            PrecipitationUi(fmt.precipitation(next24 ?: 0.0), "Próximas 24 h", detail)
        }
    }

    private fun feelsLike(apparent: Double, actual: Double, windKmh: Double?, rh: Int?): FeelsLikeUi {
        val diff = apparent - actual
        val detail = when {
            abs(diff) < 2 -> "Semelhante à temperatura real."
            diff < 0 && (windKmh ?: 0.0) >= 10 -> "O vento faz parecer mais frio."
            diff < 0 -> "Parece mais frio do que a temperatura real."
            (rh ?: 0) >= 50 -> "A humidade faz parecer mais quente."
            else -> "Parece mais quente do que a temperatura real."
        }
        return FeelsLikeUi(fmt.temp(apparent), detail)
    }

    private fun pressure(hpa: Double, forecast: Forecast): PressureUi {
        val later = forecast.hourly
            .firstOrNull { !it.time.isBefore(now.plus(Duration.ofHours(3))) }
            ?.pressureHpa
        val trend = when {
            later == null -> PressureTrend.STEADY
            later - hpa > 1.0 -> PressureTrend.RISING
            later - hpa < -1.0 -> PressureTrend.FALLING
            else -> PressureTrend.STEADY
        }
        return PressureUi(
            value = hpa.roundToInt().toString(),
            unit = "hPa",
            fraction = ((hpa - 960.0) / 100.0).coerceIn(0.0, 1.0).toFloat(),
            trend = trend,
        )
    }
}
