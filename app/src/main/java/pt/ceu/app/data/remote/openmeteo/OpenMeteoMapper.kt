package pt.ceu.app.data.remote.openmeteo

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.CurrentConditions
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.util.ConditionRules
import pt.ceu.app.domain.util.SunCalculator

class OpenMeteoMapper @Inject constructor() {

    fun map(
        response: OpenMeteoResponse,
        modelId: String,
        now: Instant = Instant.now(),
        /** 10 dias: o cartão principal mostra 24 h, a folha de cada dia usa o resto. */
        hourlyHours: Long = 240,
        /**
         * Pedido com vários modelos: a Open-Meteo devolve o bloco "current" uma só vez e sem sufixo
         * de modelo, por isso não serve para distinguir modelos; usa-se a hora mais próxima de cada um.
         */
        multiModel: Boolean = false,
    ): Forecast {
        val zone = response.zone()
        val lat = response.latitude
        val lon = response.longitude

        val allHourly = response.hourly?.let { parseHourly(Columns(it, modelId), lat, lon, zone) }.orEmpty()
        if (allHourly.isEmpty()) throw WeatherError.BadResponse(IllegalStateException("Sem dados horários para $modelId"))

        val hourStart = now.truncatedTo(ChronoUnit.HOURS)
        val windowEnd = hourStart.plus(hourlyHours, ChronoUnit.HOURS)
        val hourly = allHourly.filter { !it.time.isBefore(hourStart) && it.time.isBefore(windowEnd) }

        val daily = response.daily?.let { parseDaily(Columns(it, modelId), zone) }.orEmpty()
        val currentBlock = if (multiModel) null else response.current
        val current = parseCurrent(currentBlock?.let { Columns(it, modelId) }, allHourly, now)

        return Forecast(
            latitude = lat,
            longitude = lon,
            source = ForecastSource.OPEN_METEO,
            modelId = modelId,
            timeZone = zone,
            fetchedAt = now,
            current = current,
            hourly = hourly,
            daily = daily,
        )
    }

    private fun parseHourly(c: Columns, lat: Double, lon: Double, zone: ZoneId): List<HourlyForecast> {
        val times = c.longs("time")
        val temp = c.doubles("temperature_2m")
        val rh = c.doubles("relative_humidity_2m")
        val dew = c.doubles("dew_point_2m")
        val apparent = c.doubles("apparent_temperature")
        val pop = c.doubles("precipitation_probability")
        val precip = c.doubles("precipitation")
        val code = c.doubles("weather_code")
        val pressure = c.doubles("pressure_msl")
        val cloud = c.doubles("cloud_cover")
        val visibility = c.doubles("visibility")
        val wind = c.doubles("wind_speed_10m")
        val windDir = c.doubles("wind_direction_10m")
        val gust = c.doubles("wind_gusts_10m")
        val uv = c.doubles("uv_index")
        val isDay = c.doubles("is_day")

        return times.mapIndexedNotNull { i, epochSeconds ->
            val time = Instant.ofEpochSecond(epochSeconds ?: return@mapIndexedNotNull null)
            val t = temp.getOrNull(i) ?: return@mapIndexedNotNull null
            HourlyForecast(
                time = time,
                temperatureC = t,
                condition = condition(code.getOrNull(i), cloud.getOrNull(i), precip.getOrNull(i), t),
                isDay = isDay.getOrNull(i)?.let { it >= 0.5 } ?: SunCalculator.isDaylight(time, lat, lon, zone),
                precipitationProbability = pop.getOrNull(i)?.roundToInt(),
                precipitationMm = precip.getOrNull(i),
                apparentTemperatureC = apparent.getOrNull(i),
                relativeHumidity = rh.getOrNull(i)?.roundToInt(),
                dewPointC = dew.getOrNull(i),
                pressureHpa = pressure.getOrNull(i),
                windSpeedKmh = wind.getOrNull(i),
                windGustKmh = gust.getOrNull(i),
                windDirectionDeg = windDir.getOrNull(i),
                cloudCoverPct = cloud.getOrNull(i)?.roundToInt(),
                visibilityKm = visibility.getOrNull(i)?.let { it / 1000.0 },
                uvIndex = uv.getOrNull(i),
            )
        }
    }

    private fun parseDaily(c: Columns, zone: ZoneId): List<DailyForecast> {
        val times = c.longs("time")
        val code = c.doubles("weather_code")
        val max = c.doubles("temperature_2m_max")
        val min = c.doubles("temperature_2m_min")
        val sunrise = c.longs("sunrise")
        val sunset = c.longs("sunset")
        val uvMax = c.doubles("uv_index_max")
        val precipSum = c.doubles("precipitation_sum")
        val popMax = c.doubles("precipitation_probability_max")
        val windMax = c.doubles("wind_speed_10m_max")
        val gustMax = c.doubles("wind_gusts_10m_max")

        return times.mapIndexedNotNull { i, epochSeconds ->
            val start = epochSeconds ?: return@mapIndexedNotNull null
            val hi = max.getOrNull(i) ?: return@mapIndexedNotNull null
            val lo = min.getOrNull(i) ?: return@mapIndexedNotNull null
            DailyForecast(
                date = Instant.ofEpochSecond(start).atZone(zone).toLocalDate(),
                minC = lo,
                maxC = hi,
                condition = code.getOrNull(i)?.toInt()?.let(ConditionRules::fromWmo) ?: WeatherCondition.CLOUDY,
                precipitationProbability = popMax.getOrNull(i)?.roundToInt(),
                precipitationSumMm = precipSum.getOrNull(i),
                sunrise = sunrise.getOrNull(i)?.let(Instant::ofEpochSecond),
                sunset = sunset.getOrNull(i)?.let(Instant::ofEpochSecond),
                uvIndexMax = uvMax.getOrNull(i),
                windSpeedMaxKmh = windMax.getOrNull(i),
                windGustMaxKmh = gustMax.getOrNull(i),
            )
        }
    }

    /** Usa o bloco "current"; o que lá faltar (orvalho, visibilidade, UV) vem da hora mais próxima. */
    private fun parseCurrent(c: Columns?, hourly: List<HourlyForecast>, now: Instant): CurrentConditions {
        val nearest = hourly.minBy { abs(Duration.between(it.time, now).seconds) }
        val temp = c?.scalar("temperature_2m")
        if (c == null || temp == null) {
            return nearest.toCurrent()
        }
        val cloud = c.scalar("cloud_cover")
        val precip = c.scalar("precipitation")
        return CurrentConditions(
            time = c.scalarLong("time")?.let(Instant::ofEpochSecond) ?: now,
            temperatureC = temp,
            condition = condition(c.scalar("weather_code"), cloud, precip, temp),
            isDay = c.scalar("is_day")?.let { it >= 0.5 } ?: nearest.isDay,
            apparentTemperatureC = c.scalar("apparent_temperature"),
            relativeHumidity = c.scalar("relative_humidity_2m")?.roundToInt(),
            dewPointC = nearest.dewPointC,
            pressureHpa = c.scalar("pressure_msl"),
            windSpeedKmh = c.scalar("wind_speed_10m"),
            windGustKmh = c.scalar("wind_gusts_10m"),
            windDirectionDeg = c.scalar("wind_direction_10m"),
            visibilityKm = nearest.visibilityKm,
            uvIndex = nearest.uvIndex,
            precipitationMm = precip,
            cloudCoverPct = cloud?.roundToInt(),
        )
    }

    private fun condition(code: Double?, cloud: Double?, precip: Double?, tempC: Double): WeatherCondition =
        code?.toInt()?.let(ConditionRules::fromWmo)
            ?: ConditionRules.derive(cloud, precip ?: 0.0, tempC)

    private fun OpenMeteoResponse.zone(): ZoneId =
        timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneOffset.ofTotalSeconds(utcOffsetSeconds)

    /** Acesso a colunas com ou sem sufixo de modelo. */
    private class Columns(private val obj: JsonObject, private val modelId: String) {
        private fun element(name: String) = obj["${name}_$modelId"] ?: obj[name]

        fun doubles(name: String): List<Double?> =
            (element(name) as? JsonArray)?.map { it.jsonPrimitive.doubleOrNull }.orEmpty()

        fun longs(name: String): List<Long?> =
            (element(name) as? JsonArray)?.map { it.jsonPrimitive.longOrNull }.orEmpty()

        fun scalar(name: String): Double? = (element(name) as? JsonPrimitive)?.doubleOrNull
        fun scalarLong(name: String): Long? = (element(name) as? JsonPrimitive)?.longOrNull
    }
}

internal fun HourlyForecast.toCurrent() = CurrentConditions(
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
