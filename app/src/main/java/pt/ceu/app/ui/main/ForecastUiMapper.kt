package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.ModelCatalog
import pt.ceu.app.domain.util.MoonPhase
import pt.ceu.app.domain.model.Pollen
import pt.ceu.app.domain.model.AirQuality
import pt.ceu.app.domain.model.AqiScale
import pt.ceu.app.domain.model.PrecipitationDisplay
import pt.ceu.app.domain.util.toCurrent
import pt.ceu.app.domain.i18n.tr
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
    private val aqiScale: AqiScale = AqiScale.EU,
    private val precipitationDisplay: PrecipitationDisplay = PrecipitationDisplay.CHANCE,
) {

    fun map(location: SavedLocation, cached: Forecast, sourceLabel: String): ForecastUi {
        // Data fetched a while ago: "now" is the forecast for the current hour, not the hour of the download.
        val forecast = if (Duration.between(cached.fetchedAt, now) > Duration.ofMinutes(90)) {
            upcoming(cached).firstOrNull()?.let { cached.copy(current = it.toCurrent()) } ?: cached
        } else {
            cached
        }
        val zone = forecast.timeZone
        val today = now.atZone(zone).toLocalDate()
        val todayDaily = forecast.daily.firstOrNull { it.date == today } ?: forecast.daily.firstOrNull()
        val cur = forecast.current

        val header = HeaderUi(
            locationName = location.name,
            isDeviceLocation = location.isDeviceLocation,
            temperature = fmt.temp(cur.temperatureC),
            condition = cur.condition.label,
            highLow = todayDaily?.let { tr("Máx.: ${fmt.temp(it.maxC)} Mín.: ${fmt.temp(it.minC)}", "H: ${fmt.temp(it.maxC)} L: ${fmt.temp(it.minC)}") }.orEmpty(),
            compactLine = "${fmt.temp(cur.temperatureC)} | ${cur.condition.label}",
            sourceNote = run {
                val name = if (forecast.source == ForecastSource.IPMA || forecast.modelId == ModelCatalog.BEST_MATCH) forecast.source.displayName
                else "${ModelCatalog.name(forecast.modelId)} · Open-Meteo"
                tr("Previsão: $name", "Forecast: $name")
            },
            highLowShort = todayDaily?.let { "${fmt.temp(it.maxC)}/${fmt.temp(it.minC)}" }.orEmpty(),
            dateLabel = java.time.format.DateTimeFormatter
                .ofPattern(tr("EEEE, d 'de' MMMM", "EEEE, d MMMM"), pt.ceu.app.ui.common.appLocale)
                .format(today).uppercase(pt.ceu.app.ui.common.appLocale),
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
            rainChart = rainChart(forecast, zone),
            sunMoon = sunMoon(forecast, zone, today),
            airQuality = forecast.airQuality?.let { airQuality(it, zone) },
            pollen = forecast.airQuality?.pollen?.let(::pollen),
        )
    }

    // ---------- Summary, chart, sun and moon, air ----------

    internal fun rainChart(forecast: Forecast, zone: ZoneId): RainChartUi? {
        val hours = upcoming(forecast).take(24)
        if (hours.size < 6 || hours.none { it.precipitationProbability != null }) return null
        // IPMA gives the chance in 3-hour blocks: soften the steps so the curve reads as a trend.
        val raw = hours.map { (it.precipitationProbability ?: 0) / 100f }
        fun smooth(v: List<Float>) = v.indices.map { i -> (v[maxOf(i - 1, 0)] + v[i] + v[minOf(i + 1, v.lastIndex)]) / 3f }
        val values = smooth(smooth(raw))
        val labels = hours.indices.filter { it % 6 == 0 }.map { i ->
            i to if (i == 0) tr("Agora", "Now") else TimeFormat.hourLabel(hours[i].time, zone)
        }
        val peak = hours.maxBy { it.precipitationProbability ?: 0 }
        val description = tr(
            "Probabilidade de precipitação nas próximas 24 horas: máxima de ${peak.precipitationProbability ?: 0}% às ${TimeFormat.time(peak.time, zone)}.",
            "Chance of precipitation over the next 24 hours: highest ${peak.precipitationProbability ?: 0}% at ${TimeFormat.time(peak.time, zone)}.",
        )
        return RainChartUi(values, labels, description)
    }

    internal fun sunMoon(forecast: Forecast, zone: ZoneId, today: LocalDate): SunMoonUi? {
        val day = forecast.daily.firstOrNull { it.date == today } ?: return null
        val rise = day.sunrise ?: return null
        val set = day.sunset ?: return null
        val length = Duration.between(rise, set)
        val progress = if (now.isBefore(rise) || now.isAfter(set)) null
        else (Duration.between(rise, now).seconds.toFloat() / length.seconds).coerceIn(0f, 1f)
        val cycle = MoonPhase.cycle(now)
        val dateFmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM")
        return SunMoonUi(
            sunrise = TimeFormat.time(rise, zone),
            sunset = TimeFormat.time(set, zone),
            sunProgress = progress,
            dayLength = tr("${length.toHours()} h ${length.toMinutesPart()} min de luz do dia", "${length.toHours()} h ${length.toMinutesPart()} min of daylight"),
            moonName = MoonPhase.name(cycle),
            moonCycle = cycle.toFloat(),
            moonIllumination = "${(MoonPhase.illumination(cycle) * 100).roundToInt()}%",
            nextFullMoon = MoonPhase.next(0.5, now).atZone(zone).format(dateFmt),
            nextNewMoon = MoonPhase.next(0.0, now).atZone(zone).format(dateFmt),
        )
    }

    internal fun airQuality(a: AirQuality, zone: ZoneId): AirQualityUi {
        if (aqiScale == AqiScale.US && a.usAqi != null) return usAirQuality(a, a.usAqi, zone)
        val (level, advice) = when {
            a.europeanAqi <= 20 -> tr("Bom", "Good") to tr("A qualidade do ar é boa.", "Air quality is good.")
            a.europeanAqi <= 40 -> tr("Razoável", "Fair") to tr("A qualidade do ar é aceitável.", "Air quality is acceptable.")
            a.europeanAqi <= 60 -> tr("Moderado", "Moderate") to tr("Pessoas sensíveis devem reduzir o esforço ao ar livre.", "Sensitive people should reduce outdoor exertion.")
            a.europeanAqi <= 80 -> tr("Fraco", "Poor") to tr("Reduza a atividade intensa ao ar livre.", "Reduce intense outdoor activity.")
            a.europeanAqi <= 100 -> tr("Muito fraco", "Very poor") to tr("Evite a atividade intensa ao ar livre.", "Avoid intense outdoor activity.")
            else -> tr("Extremamente fraco", "Extremely poor") to tr("Evite estar ao ar livre.", "Avoid being outdoors.")
        }
        val bars = a.hourly.map { it.aqi }
        val labels = a.hourly.indices.filter { it % 6 == 0 }.map { it to TimeFormat.hourLabel(a.hourly[it].time, zone) }
        val detail = listOfNotNull(
            a.pm25?.let { "PM2,5: ${it.roundToInt()} µg/m³" },
            a.pm10?.let { "PM10: ${it.roundToInt()} µg/m³" },
        ).joinToString(" · ").ifEmpty { null }
        return AirQualityUi(a.europeanAqi, level, advice, (a.europeanAqi / 100f).coerceIn(0f, 1f), bars, labels, detail, AqiScale.EU)
    }

    /** US EPA index: 0–50 good … above 300 hazardous. */
    private fun usAirQuality(a: AirQuality, aqi: Int, zone: ZoneId): AirQualityUi {
        val (level, advice) = when {
            aqi <= 50 -> tr("Bom", "Good") to tr("A qualidade do ar é boa.", "Air quality is good.")
            aqi <= 100 -> tr("Moderado", "Moderate") to tr("Aceitável; pessoas muito sensíveis devem ter cuidado.", "Acceptable; unusually sensitive people should take care.")
            aqi <= 150 -> tr("Prejudicial a grupos sensíveis", "Unhealthy for sensitive groups") to tr("Pessoas sensíveis devem reduzir o esforço ao ar livre.", "Sensitive people should reduce outdoor exertion.")
            aqi <= 200 -> tr("Prejudicial", "Unhealthy") to tr("Reduza a atividade intensa ao ar livre.", "Reduce intense outdoor activity.")
            aqi <= 300 -> tr("Muito prejudicial", "Very unhealthy") to tr("Evite a atividade intensa ao ar livre.", "Avoid intense outdoor activity.")
            else -> tr("Perigoso", "Hazardous") to tr("Evite estar ao ar livre.", "Avoid being outdoors.")
        }
        val hours = a.hourly.filter { it.usAqi != null }
        val bars = hours.map { it.usAqi!! }
        val labels = hours.indices.filter { it % 6 == 0 }.map { it to TimeFormat.hourLabel(hours[it].time, zone) }
        val detail = listOfNotNull(
            a.pm25?.let { "PM2,5: ${it.roundToInt()} µg/m³" },
            a.pm10?.let { "PM10: ${it.roundToInt()} µg/m³" },
        ).joinToString(" · ").ifEmpty { null }
        return AirQualityUi(aqi, level, advice, (aqi / 300f).coerceIn(0f, 1f), bars, labels, detail, AqiScale.US)
    }

    internal fun pollen(p: Pollen): PollenUi {
        fun item(name: String, grains: Double): PollenItemUi {
            val index = when {
                grains < 1 -> 0
                grains < 10 -> 1
                grains < 50 -> 2
                grains < 200 -> 3
                else -> 4
            }
            val level = listOf(tr("Nenhum", "None"), tr("Baixo", "Low"), tr("Moderado", "Moderate"), tr("Alto", "High"), tr("Muito alto", "Very high"))[index]
            return PollenItemUi(name, level, index)
        }
        return PollenUi(
            listOf(
                item(tr("Árvores", "Trees"), p.trees),
                item(tr("Gramíneas", "Grasses"), p.grasses),
                item(tr("Ervas", "Weeds"), p.weeds),
            ),
        )
    }

    // ---------- Hourly ----------

    /** Hours from the current one on: a cached forecast fetched hours ago must not start in the past. */
    private fun upcoming(forecast: Forecast) = forecast.hourly.filter { it.time.plus(Duration.ofHours(1)).isAfter(now) }

    internal fun hourlyItems(forecast: Forecast, zone: ZoneId): List<HourlyItemUi> =
        itemsFor(forecast, upcoming(forecast).take(hourlyCount), zone)

    /** Items (hours + sunrise/sunset) for a list of hours; the current hour is called "Agora" (now). */
    private fun itemsFor(forecast: Forecast, hours: List<HourlyForecast>, zone: ZoneId): List<HourlyItemUi> {
        if (hours.isEmpty()) return emptyList()
        val sunEvents = forecast.daily
            .flatMap { listOfNotNull(it.sunrise?.let { t -> t to true }, it.sunset?.let { t -> t to false }) }
            .sortedBy { it.first }

        val items = mutableListOf<HourlyItemUi>()
        hours.forEachIndexed { i, h ->
            val isNow = i == 0 && !now.isBefore(h.time) && now.isBefore(h.time.plus(Duration.ofHours(1)))
            items += hourItem(h, if (isNow) tr("Agora", "Now") else TimeFormat.hourLabel(h.time, zone))
            val next = hours.getOrNull(i + 1)?.time ?: return@forEachIndexed
            val from = if (h.time.isAfter(now)) h.time else now
            sunEvents
                .filter { (t, _) -> !t.isBefore(from) && t.isBefore(next) }
                .forEach { (t, sunrise) ->
                    val label = if (sunrise) tr("Nascer do sol", "Sunrise") else tr("Pôr do sol", "Sunset")
                    val time = TimeFormat.time(t, zone)
                    items += HourlyItemUi.SunEvent(time, sunrise, label, tr("$label às $time", "$label at $time"))
                }
        }
        return items
    }

    private fun hourItem(h: HourlyForecast, label: String): HourlyItemUi.Hour {
        val amount = h.precipitationMm?.takeIf { precipitationDisplay == PrecipitationDisplay.AMOUNT }
        val chance = if (amount != null) {
            amount.takeIf { it >= 0.05 }?.let(fmt::precipitation)
        } else {
            h.precipitationProbability?.let { "$it%" }
        }
        val temp = fmt.temp(h.temperatureC)
        val description = buildString {
            append(if (label == tr("Agora", "Now")) tr("Agora", "Now") else label)
            append(", ${h.condition.label}, $temp")
            if (chance != null) {
                if (amount != null) append(tr(", $chance de precipitação", ", $chance of precipitation"))
                else append(tr(", $chance de probabilidade de precipitação", ", $chance chance of precipitation"))
            }
            h.windSpeedKmh?.let { append(tr(", vento ${fmt.wind(it)}", ", wind ${fmt.wind(it)}")) }
        }
        return HourlyItemUi.Hour(
            label, h.condition, h.isDay, temp, chance, description,
            windDirectionDeg = h.windDirectionDeg?.toFloat(),
            windSpeed = h.windSpeedKmh?.let(fmt::wind),
        )
    }

    internal fun hourlySummary(forecast: Forecast, todayDaily: DailyForecast?, zone: ZoneId): String {
        val upcoming = upcoming(forecast).take(24)
        val nowWet = forecast.current.condition.isPrecipitation
        if (nowWet) {
            val stop = upcoming.indexOfFirst { !it.condition.isPrecipitation }
            return if (stop > 0) {
                tr("${forecast.current.condition.label} a terminar por volta das ${TimeFormat.time(upcoming[stop].time, zone)}.", "${forecast.current.condition.label} ending around ${TimeFormat.time(upcoming[stop].time, zone)}.")
            } else {
                tr("${forecast.current.condition.label} nas próximas horas.", "${forecast.current.condition.label} in the next few hours.")
            }
        }
        val firstWet = upcoming.firstOrNull {
            it.condition.isPrecipitation || (it.precipitationProbability ?: 0) >= 60
        }
        if (firstWet != null) {
            val label = if (firstWet.condition.isPrecipitation) firstWet.condition.label.lowercase() else tr("precipitação", "precipitation")
            return tr("Possibilidade de $label por volta das ${TimeFormat.time(firstWet.time, zone)}.", "Chance of $label around ${TimeFormat.time(firstWet.time, zone)}.")
        }
        val maxGust = upcoming.mapNotNull { it.windGustKmh }.maxOrNull()
        if (maxGust != null && maxGust >= 50) {
            return tr("Rajadas de vento até ${fmt.wind(maxGust)} nas próximas horas.", "Wind gusts up to ${fmt.wind(maxGust)} in the next few hours.")
        }
        val condition = todayDaily?.condition ?: forecast.current.condition
        return tr("${condition.label} durante o resto do dia.", "${condition.label} for the rest of the day.")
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
            val amount = d.precipitationSumMm?.takeIf { precipitationDisplay == PrecipitationDisplay.AMOUNT }
            val chance = if (amount != null) {
                amount.takeIf { it >= 0.1 }?.let(fmt::precipitation)
            } else {
                d.precipitationProbability?.takeIf { it >= 20 }?.let { "${(it / 10.0).roundToInt() * 10}%" }
            }
            val label = if (d.date == today) tr("hoje", "Today") else java.time.format.DateTimeFormatter
                .ofPattern(tr("EEEE", "EEE"), pt.ceu.app.ui.common.appLocale).format(d.date)
                .removeSuffix("-feira")
                .let { tr(it.lowercase(), it.replaceFirstChar { c -> c.uppercase() }) }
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
                    append(tr(", mínima ${fmt.temp(d.minC)}, máxima ${fmt.temp(d.maxC)}", ", low ${fmt.temp(d.minC)}, high ${fmt.temp(d.maxC)}"))
                    if (chance != null) append(tr(", $chance de probabilidade de precipitação", ", $chance chance of precipitation"))
                },
                detail = dayDetail(forecast, d, today),
                windSpeed = (d.windSpeedMaxKmh ?: windiest(forecast, d)?.windSpeedKmh)?.let(fmt::wind),
                windDirectionDeg = windiest(forecast, d)?.windDirectionDeg?.toFloat(),
                shortDay = TimeFormat.shortDay(d.date, today),
                dateLabel = java.time.format.DateTimeFormatter.ofPattern("d MMM", pt.ceu.app.ui.common.appLocale)
                    .format(d.date).replace(".", "").lowercase(),
                isToday = isToday,
                precipitationMm = d.precipitationSumMm,
                precipitationAmount = d.precipitationSumMm?.let { fmt.precipitation(it).substringBeforeLast(' ') },
                precipitationIntensity = d.precipitationIntensity?.takeIf { (d.precipitationProbability ?: 100) >= 20 },
                chancePercent = d.precipitationProbability,
                wind = d.windGustMaxKmh?.let(fmt::windNumber)
                    ?: (d.windSpeedMaxKmh ?: windiest(forecast, d)?.windSpeedKmh)?.let(fmt::windNumber)
                    ?: d.windClass?.let { windClassLabel(it) },
                windIsGust = d.windGustMaxKmh != null,
                windStrong = d.windGustMaxKmh?.let { it >= 60 }
                    ?: (d.windSpeedMaxKmh ?: windiest(forecast, d)?.windSpeedKmh)?.let { it >= 40 }
                    ?: ((d.windClass ?: 0) >= 3),
                precipitationUnit = fmt.precipitation(0.0).substringAfterLast(' '),
                windUnit = fmt.windUnitLabel,
                amountSource = tr("média de modelos", "model blend").takeIf { forecast.source == ForecastSource.IPMA && (d.precipitationSumMm != null || d.windGustMaxKmh != null) },
            )
        }
    }

    private fun windClassLabel(c: Int) = when (c) {
        1 -> tr("Fraco", "Light")
        2 -> tr("Mod.", "Mod.")
        3 -> tr("Forte", "Strong")
        else -> tr("M. forte", "V. strong")
    }

    /** The day's windiest hour (for the arrow under each day). */
    private fun windiest(forecast: Forecast, d: DailyForecast): HourlyForecast? =
        forecast.hourly
            .filter { it.time.atZone(forecast.timeZone).toLocalDate() == d.date && it.windSpeedKmh != null }
            .maxByOrNull { it.windSpeedKmh!! }

    private fun dayDetail(forecast: Forecast, d: DailyForecast, today: LocalDate): DayDetailUi {
        val zone = forecast.timeZone
        val hours = forecast.hourly.filter { it.time.atZone(zone).toLocalDate() == d.date }
        val facts = buildList {
            if (d.precipitationSumMm != null || d.precipitationProbability != null) {
                val parts = listOfNotNull(
                    d.precipitationSumMm?.let(fmt::precipitation),
                    d.precipitationProbability?.let { tr("$it% de probabilidade", "$it% chance") },
                )
                add(tr("Precipitação", "Precipitation") to parts.joinToString(" · "))
            }
            d.windSpeedMaxKmh?.let { wind ->
                add(tr("Vento máximo", "Max wind") to (fmt.wind(wind) + (d.windGustMaxKmh?.let { tr(" · rajadas ${fmt.wind(it)}", " · gusts ${fmt.wind(it)}") } ?: "")))
            }
            if (d.sunrise != null || d.sunset != null) {
                val parts = listOfNotNull(
                    d.sunrise?.let { tr("nascer ${TimeFormat.time(it, zone)}", "sunrise ${TimeFormat.time(it, zone)}") },
                    d.sunset?.let { tr("pôr ${TimeFormat.time(it, zone)}", "sunset ${TimeFormat.time(it, zone)}") },
                )
                add(tr("Sol", "Sun") to parts.joinToString(" · ").replaceFirstChar { it.uppercase() })
            }
            d.uvIndexMax?.let { add(tr("Índice UV máximo", "Max UV index") to it.roundToInt().toString()) }
        }
        return DayDetailUi(
            title = TimeFormat.dayTitle(d.date, today),
            summary = tr("${d.condition.label} · Máx.: ${fmt.temp(d.maxC)} Mín.: ${fmt.temp(d.minC)}", "${d.condition.label} · H: ${fmt.temp(d.maxC)} L: ${fmt.temp(d.minC)}"),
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
                    detail = cur.dewPointC?.let { tr("O ponto de orvalho é de ${fmt.temp(it)} neste momento.", "The dew point is ${fmt.temp(it)} right now.") },
                )
            },
            visibility = cur.visibilityKm?.let { km ->
                VisibilityUi(
                    value = fmt.visibility(km),
                    detail = when {
                        cur.condition == WeatherCondition.FOG && km < 5 -> tr("O nevoeiro está a reduzir a visibilidade.", "Fog is reducing visibility.")
                        km >= 10 -> tr("Visibilidade perfeita.", "Perfectly clear view.")
                        km >= 5 -> tr("Boa visibilidade.", "Good visibility.")
                        km >= 1 -> tr("Visibilidade moderada.", "Moderate visibility.")
                        else -> tr("Visibilidade reduzida.", "Poor visibility.")
                    },
                )
            },
            pressure = cur.pressureHpa?.let { pressure(it, forecast) },
        )
    }

    private fun uv(value: Double, forecast: Forecast, zone: ZoneId, today: LocalDate): UvUi {
        val index = value.roundToInt()
        val level = when {
            index <= 2 -> tr("Baixo", "Low")
            index <= 5 -> tr("Moderado", "Moderate")
            index <= 7 -> tr("Elevado", "High")
            index <= 10 -> tr("Muito elevado", "Very high")
            else -> tr("Extremo", "Extreme")
        }
        val todayHours = forecast.hourly.filter { it.time.atZone(zone).toLocalDate() == today && it.uvIndex != null }
        val high = todayHours.filter { (it.uvIndex ?: 0.0) >= 3.0 }
        val advice = when {
            high.isEmpty() -> tr("Baixo para o resto do dia.", "Low for the rest of the day.")
            index >= 3 -> tr("Use proteção solar até às ${TimeFormat.time(high.last().time.plus(Duration.ofHours(1)), zone)}.", "Use sun protection until ${TimeFormat.time(high.last().time.plus(Duration.ofHours(1)), zone)}.")
            else -> tr("Use proteção solar a partir das ${TimeFormat.time(high.first().time, zone)}.", "Use sun protection from ${TimeFormat.time(high.first().time, zone)}.")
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
            now.isBefore(rise) -> Triple(tr("NASCER DO SOL", "SUNRISE"), rise, tr("Pôr do sol: ${TimeFormat.time(set, zone)}", "Sunset: ${TimeFormat.time(set, zone)}"))
            now.isBefore(set) -> Triple(
                tr("PÔR DO SOL", "SUNSET"),
                set,
                tr("Nascer do sol: ${TimeFormat.time(tomorrow?.sunrise ?: rise, zone)}", "Sunrise: ${TimeFormat.time(tomorrow?.sunrise ?: rise, zone)}"),
            )
            else -> Triple(
                tr("NASCER DO SOL", "SUNRISE"),
                tomorrow?.sunrise ?: rise.plus(Duration.ofDays(1)),
                tr("Pôr do sol: ${TimeFormat.time(tomorrow?.sunset ?: set, zone)}", "Sunset: ${TimeFormat.time(tomorrow?.sunset ?: set, zone)}"),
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
        val next24 = upcoming(forecast)
            .filter { it.time.isBefore(now.plus(Duration.ofHours(24))) }
            .mapNotNull { it.precipitationMm }
            .takeIf { it.isNotEmpty() }
            ?.sum()
        val today = todayDaily?.precipitationSumMm
        if (today == null && next24 == null) {
            // IPMA gives no amounts, only the chance: show the day's chance instead.
            val chance = todayDaily?.precipitationProbability ?: return null
            return PrecipitationUi("$chance%", tr("Hoje", "Today"), tr("Probabilidade de precipitação hoje.", "Chance of precipitation today."))
        }
        val detail = when {
            next24 == null -> tr("Total previsto para hoje.", "Expected total for today.")
            next24 < 0.05 -> tr("Sem precipitação prevista nas próximas 24 h.", "No precipitation expected in the next 24 h.")
            else -> tr("Prevê-se ${fmt.precipitation(next24)} nas próximas 24 h.", "${fmt.precipitation(next24)} expected in the next 24 h.")
        }
        return if (today != null) {
            PrecipitationUi(fmt.precipitation(today), tr("Hoje", "Today"), detail)
        } else {
            PrecipitationUi(fmt.precipitation(next24 ?: 0.0), tr("Próximas 24 h", "Next 24 h"), detail)
        }
    }

    private fun feelsLike(apparent: Double, actual: Double, windKmh: Double?, rh: Int?): FeelsLikeUi {
        val diff = apparent - actual
        val detail = when {
            abs(diff) < 2 -> tr("Semelhante à temperatura real.", "Similar to the actual temperature.")
            diff < 0 && (windKmh ?: 0.0) >= 10 -> tr("O vento faz parecer mais frio.", "Wind is making it feel colder.")
            diff < 0 -> tr("Parece mais frio do que a temperatura real.", "Feels colder than the actual temperature.")
            (rh ?: 0) >= 50 -> tr("A humidade faz parecer mais quente.", "Humidity is making it feel warmer.")
            else -> tr("Parece mais quente do que a temperatura real.", "Feels warmer than the actual temperature.")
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
