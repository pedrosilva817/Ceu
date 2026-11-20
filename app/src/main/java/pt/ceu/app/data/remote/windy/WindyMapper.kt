package pt.ceu.app.data.remote.windy

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import pt.ceu.app.data.remote.openmeteo.toCurrent
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.util.ConditionRules
import pt.ceu.app.domain.util.DailyAggregator
import pt.ceu.app.domain.util.SunCalculator
import pt.ceu.app.domain.util.Units

/**
 * Converte a resposta da Windy para [Forecast]:
 * - unidades a partir do campo "units" (K → °C, m/s → km/h, m → mm, Pa → hPa);
 * - vento a partir das componentes u/v;
 * - precipitação "past3h" convertida para o intervalo real entre pontos (1 h ou 3 h);
 * - condição derivada de nebulosidade, precipitação, tipo, CAPE e humidade;
 * - diária agregada a partir da série; nascer/pôr do sol calculados.
 *
 * Nota: "pressure-surface" é a pressão à superfície, não reduzida ao nível do mar.
 */
class WindyMapper @Inject constructor() {

    fun map(
        json: JsonObject,
        latitude: Double,
        longitude: Double,
        modelId: String,
        zone: ZoneId,
        now: Instant = Instant.now(),
        hourlyHours: Long = 240,
    ): Forecast {
        val ts = json["ts"]?.jsonArray?.mapNotNull { it.jsonPrimitive.longOrNull }?.map(Instant::ofEpochMilli)
        if (ts.isNullOrEmpty()) throw WeatherError.BadResponse(IllegalStateException("Resposta da Windy sem \"ts\""))

        val units: Map<String, String?> =
            json["units"]?.jsonObject?.mapValues { (_, v) -> v.jsonPrimitive.contentOrNull }.orEmpty()

        fun series(name: String): List<Double?> {
            val key = "$name-surface"
            val arr = json[key] as? JsonArray ?: return List(ts.size) { null }
            val unit = units[key]
            return List(ts.size) { i ->
                arr.getOrNull(i)?.jsonPrimitive?.doubleOrNull?.let { Units.fromWindyUnit(it, unit) }
            }
        }

        val temp = series("temp")
        val dew = series("dewpoint")
        val rh = series("rh")
        val pressure = series("pressure")
        val windU = series("wind_u")
        val windV = series("wind_v")
        val gust = series("gust")
        val precip3h = series("past3hprecip")
        val conv3h = series("past3hconvprecip")
        val ptype = series("ptype")
        val cape = series("cape")
        val low = series("lclouds")
        val mid = series("mclouds")
        val high = series("hclouds")

        val entries = ts.indices.mapNotNull { i ->
            val t = temp[i] ?: return@mapNotNull null
            val stepH = stepHours(ts, i)
            // "past3h" = acumulado nas 3 h anteriores; com passos de 1 h só conta a fração do intervalo.
            val share = min(stepH, 3.0) / 3.0
            val precip = precip3h[i]?.let { max(0.0, it) * share }
            val conv = conv3h[i]?.let { max(0.0, it) * share }
            val u = windU[i]
            val v = windV[i]
            val cloud = totalCloud(low[i], mid[i], high[i])
            val humidity = rh[i] ?: dew[i]?.let { Units.relativeHumidity(t, it) }
            val windKmh = if (u != null && v != null) Units.windSpeed(u, v) else null

            HourlyForecast(
                time = ts[i],
                temperatureC = t,
                condition = ConditionRules.derive(
                    cloudCoverPct = cloud,
                    precipitationMmPerHour = (precip ?: 0.0) / stepH,
                    temperatureC = t,
                    precipitationType = ptype[i]?.roundToInt(),
                    relativeHumidity = humidity,
                    capeJkg = cape[i],
                    convectiveMmPerHour = conv?.div(stepH),
                ),
                isDay = SunCalculator.isDaylight(ts[i], latitude, longitude, zone),
                precipitationMm = precip?.let { (it * 10).roundToInt() / 10.0 },
                apparentTemperatureC = Units.apparentTemperature(t, humidity, windKmh),
                relativeHumidity = humidity?.roundToInt(),
                dewPointC = dew[i] ?: humidity?.let { Units.dewPoint(t, it) },
                pressureHpa = pressure[i],
                windSpeedKmh = windKmh,
                windGustKmh = gust[i],
                windDirectionDeg = if (u != null && v != null) Units.windDirection(u, v) else null,
                cloudCoverPct = cloud?.roundToInt(),
            )
        }
        if (entries.isEmpty()) throw WeatherError.BadResponse(IllegalStateException("Windy sem temperaturas"))

        val currentIndex = entries.indices.minBy { abs(Duration.between(entries[it].time, now).seconds) }
        val windowEnd = now.plus(Duration.ofHours(hourlyHours))
        val hourly = entries.drop(currentIndex).filter { it.time.isBefore(windowEnd) }

        val today = now.atZone(zone).toLocalDate()
        val daily = DailyAggregator.aggregate(
            hourly = entries.filter { !it.time.atZone(zone).toLocalDate().isBefore(today) },
            zone = zone,
            latitude = latitude,
            longitude = longitude,
        )

        return Forecast(
            latitude = latitude,
            longitude = longitude,
            source = ForecastSource.WINDY,
            modelId = modelId,
            timeZone = zone,
            fetchedAt = now,
            current = entries[currentIndex].toCurrent(),
            hourly = hourly,
            daily = daily,
        )
    }

    /** Duração do intervalo que termina no ponto i (em horas). */
    private fun stepHours(ts: List<Instant>, i: Int): Double {
        val minutes = when {
            i > 0 -> Duration.between(ts[i - 1], ts[i]).toMinutes()
            ts.size > 1 -> Duration.between(ts[0], ts[1]).toMinutes()
            else -> 180
        }
        return (minutes / 60.0).coerceIn(0.25, 24.0)
    }

    /** Nebulosidade total assumindo camadas independentes (sobreposição aleatória). */
    private fun totalCloud(vararg layers: Double?): Double? {
        val known = layers.filterNotNull()
        if (known.isEmpty()) return null
        val clear = known.fold(1.0) { acc, pct -> acc * (1.0 - pct.coerceIn(0.0, 100.0) / 100.0) }
        return (1.0 - clear) * 100.0
    }
}
