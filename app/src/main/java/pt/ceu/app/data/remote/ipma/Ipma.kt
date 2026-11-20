package pt.ceu.app.data.remote.ipma

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import pt.ceu.app.data.remote.openmeteo.toCurrent
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.WeatherProvider
import pt.ceu.app.domain.util.SunCalculator
import pt.ceu.app.domain.util.Units
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * IPMA — Instituto Português do Mar e da Atmosfera (dados abertos, sem chave).
 * Base URL: https://api.ipma.pt/
 *
 * - Locais: 35 capitais de distrito e ilhas (distrits-islands.json).
 * - Previsão agregada por local: horária (idPeriodo 1, ~3 dias), de 3 em 3 horas (idPeriodo 3)
 *   e diária (idPeriodo 24, 10 dias). Valores em texto; "-99" significa sem dado.
 * - Não fornece quantidades de precipitação, só probabilidade.
 */
interface IpmaApi {
    @GET("open-data/distrits-islands.json")
    suspend fun locations(): IpmaLocations

    @GET("public-data/forecast/aggregate/{id}.json")
    suspend fun aggregate(@Path("id") globalIdLocal: Int): List<IpmaEntry>
}

@Serializable
data class IpmaLocations(val data: List<IpmaLocation> = emptyList())

@Serializable
data class IpmaLocation(
    val globalIdLocal: Int,
    val local: String,
    val latitude: String,
    val longitude: String,
)

@Serializable
data class IpmaEntry(
    val idPeriodo: Int,
    val dataPrev: String,
    val tMed: String? = null,
    val tMin: String? = null,
    val tMax: String? = null,
    val hR: String? = null,
    val ffVento: String? = null,
    val ddVento: String? = null,
    val probabilidadePrecipita: String? = null,
    val idTipoTempo: Int? = null,
    val utci: String? = null,
    val iUv: String? = null,
)

class IpmaMapper @Inject constructor() {

    fun map(
        entries: List<IpmaEntry>,
        latitude: Double,
        longitude: Double,
        zone: ZoneId,
        now: Instant = Instant.now(),
        hourlyHours: Long = 240,
    ): Forecast {
        val all = entries
            .filter { it.idPeriodo == 1 || it.idPeriodo == 3 }
            .mapNotNull { e -> hour(e, latitude, longitude, zone) }
            .distinctBy { it.time }
            .sortedBy { it.time }
        if (all.isEmpty()) throw WeatherError.BadResponse(IllegalStateException("IPMA sem previsão horária"))

        val currentIndex = all.indices.minBy { abs(Duration.between(all[it].time, now).seconds) }
        val end = now.plus(Duration.ofHours(hourlyHours))
        val hourly = all.drop(currentIndex).filter { it.time.isBefore(end) }

        val daily = entries
            .filter { it.idPeriodo == 24 }
            .mapNotNull { e -> day(e, all, latitude, longitude, zone) }
            .sortedBy { it.date }
            .filter { !it.date.isBefore(now.atZone(zone).toLocalDate()) }
            .take(10)

        return Forecast(
            latitude = latitude,
            longitude = longitude,
            source = ForecastSource.IPMA,
            modelId = MODEL_ID,
            timeZone = zone,
            fetchedAt = now,
            current = all[currentIndex].toCurrent(),
            hourly = hourly,
            daily = daily,
        )
    }

    private fun hour(e: IpmaEntry, lat: Double, lon: Double, zone: ZoneId): HourlyForecast? {
        val time = parseTime(e.dataPrev, zone) ?: return null
        val t = e.tMed.num() ?: return null
        val rh = e.hR.num()
        return HourlyForecast(
            time = time,
            temperatureC = t,
            condition = condition(e.idTipoTempo),
            isDay = SunCalculator.isDaylight(time, lat, lon, zone),
            precipitationProbability = e.probabilidadePrecipita.num()?.roundToInt(),
            apparentTemperatureC = e.utci.num(),
            relativeHumidity = rh?.roundToInt(),
            dewPointC = rh?.let { Units.dewPoint(t, it) },
            windSpeedKmh = e.ffVento.num(),
            windDirectionDeg = direction(e.ddVento),
        )
    }

    private fun day(e: IpmaEntry, hours: List<HourlyForecast>, lat: Double, lon: Double, zone: ZoneId): DailyForecast? {
        val date = runCatching { LocalDateTime.parse(e.dataPrev).toLocalDate() }.getOrNull() ?: return null
        val min = e.tMin.num() ?: return null
        val max = e.tMax.num() ?: return null
        val sun = SunCalculator.sunTimes(date, lat, lon)
        val dayHours = hours.filter { it.time.atZone(zone).toLocalDate() == date }
        return DailyForecast(
            date = date,
            minC = min,
            maxC = max,
            condition = condition(e.idTipoTempo),
            precipitationProbability = e.probabilidadePrecipita.num()?.roundToInt(),
            sunrise = sun.sunrise,
            sunset = sun.sunset,
            uvIndexMax = e.iUv.num(),
            windSpeedMaxKmh = dayHours.mapNotNull { it.windSpeedKmh }.maxOrNull(),
        )
    }

    private fun parseTime(value: String, zone: ZoneId): Instant? =
        runCatching { LocalDateTime.parse(value).atZone(zone).toInstant() }.getOrNull()

    /** "-99" (e semelhantes) é o código do IPMA para "sem dado". */
    private fun String?.num(): Double? = this?.toDoubleOrNull()?.takeIf { it > -90.0 }

    private fun direction(value: String?): Double? = when (value?.uppercase()) {
        "N" -> 0.0
        "NE" -> 45.0
        "E" -> 90.0
        "SE" -> 135.0
        "S" -> 180.0
        "SW", "SO" -> 225.0
        "W", "O" -> 270.0
        "NW", "NO" -> 315.0
        else -> null
    }

    companion object {
        const val MODEL_ID = "ipma"

        /** Tipos de tempo do IPMA (weather-type-classe.json) → condição da app. */
        fun condition(id: Int?): WeatherCondition = when (id) {
            1, 22 -> WeatherCondition.CLEAR // 22 = geada (céu limpo)
            2 -> WeatherCondition.MOSTLY_CLEAR
            3, 25 -> WeatherCondition.PARTLY_CLOUDY
            4, 5, 24, 27 -> WeatherCondition.CLOUDY
            7, 10, 13, 15 -> WeatherCondition.DRIZZLE
            6, 9, 12 -> WeatherCondition.RAIN
            8, 11, 14 -> WeatherCondition.HEAVY_RAIN
            16, 17, 26 -> WeatherCondition.FOG
            18, 28 -> WeatherCondition.SNOW
            21, 29, 30 -> WeatherCondition.SLEET
            19, 20, 23 -> WeatherCondition.THUNDERSTORM
            else -> WeatherCondition.CLOUDY
        }
    }
}

@Singleton
class IpmaProvider @Inject constructor(
    private val api: IpmaApi,
    private val mapper: IpmaMapper,
) : WeatherProvider {

    override val source = ForecastSource.IPMA

    override val models = listOf(
        WeatherModel(source, IpmaMapper.MODEL_ID, "IPMA", "Portugal: horária até 3 dias, diária até 10 dias"),
    )

    private val mutex = Mutex()
    private var locations: List<IpmaLocation>? = null

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast =
        safeApiCall {
            val nearest = locations()
                .minByOrNull { distanceKm(lat, lon, it.latitude.toDouble(), it.longitude.toDouble()) }
                ?: throw WeatherError.BadResponse(IllegalStateException("Lista de locais do IPMA vazia"))
            if (distanceKm(lat, lon, nearest.latitude.toDouble(), nearest.longitude.toDouble()) > MAX_DISTANCE_KM) {
                throw WeatherError.OutsideCoverage(source.displayName)
            }
            // Açores têm fuso próprio; continente e Madeira seguem a hora de Lisboa.
            val zone = if (nearest.longitude.toDouble() < -20.0) ZoneId.of("Atlantic/Azores") else ZoneId.of("Europe/Lisbon")
            mapper.map(api.aggregate(nearest.globalIdLocal), lat, lon, zone, Instant.now())
        }

    private suspend fun locations(): List<IpmaLocation> = mutex.withLock {
        locations ?: api.locations().data.also { locations = it }
    }

    companion object {
        /** Os locais do IPMA são capitais de distrito; acima disto a previsão já não representa o sítio. */
        const val MAX_DISTANCE_KM = 60.0

        internal fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * asin(sqrt(a))
        }
    }
}
