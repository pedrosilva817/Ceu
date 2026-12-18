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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.IPMA_MODEL_ID
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.util.Units
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * IPMA — Instituto Português do Mar e da Atmosfera (open data, no key). Base URL https://api.ipma.pt/
 *
 * - 423 locations: every municipality, plus islands and beaches (forecast/locations.json).
 * - Aggregated forecast per location: hourly (idPeriodo 1, ~3 days), 3-hourly (idPeriodo 3, to
 *   day 6) and daily (idPeriodo 24, 10 days). Values are strings; "-99" means no data.
 * - Gives a chance and an intensity of precipitation, not amounts (mm).
 */
interface IpmaApi {
    @GET("public-data/forecast/locations.json")
    suspend fun locations(): List<IpmaLocation>

    @GET("public-data/forecast/aggregate/{id}.json")
    suspend fun aggregate(@Path("id") locationId: Int): List<IpmaEntry>
}

@Serializable
data class IpmaLocation(
    @SerialName("globalIdLocal") val locationId: Int,
    @SerialName("local") val name: String,
    val latitude: String,
    val longitude: String,
    @SerialName("idRegiao") val regionId: Int = 1,
)

/** One forecast row. Property names are English; [SerialName] keeps IPMA's Portuguese JSON keys. */
@Serializable
data class IpmaEntry(
    /** 1 = hourly, 3 = 3-hourly, 24 = daily. */
    @SerialName("idPeriodo") val periodId: Int,
    @SerialName("dataPrev") val forecastTime: String,
    @SerialName("tMed") val tempMean: String? = null,
    @SerialName("tMin") val tempMin: String? = null,
    @SerialName("tMax") val tempMax: String? = null,
    @SerialName("hR") val humidity: String? = null,
    @SerialName("ffVento") val windSpeed: String? = null,
    @SerialName("ddVento") val windDirection: String? = null,
    @SerialName("probabilidadePrecipita") val precipitationProbability: String? = null,
    @SerialName("idTipoTempo") val weatherTypeId: Int? = null,
    /** 0 none, 1 weak, 2 moderate, 3 strong. */
    @SerialName("idIntensidadePrecipita") val precipitationIntensity: Int? = null,
    val utci: String? = null,
    @SerialName("iUv") val uvIndex: String? = null,
)

/**
 * Puts IPMA's forecast over the blended one: wherever IPMA has a value (temperature, sky, chance and
 * kind of rain, humidity, wind, feels-like, daily min/max/UV) IPMA wins; what IPMA does not provide
 * (pressure, visibility, hourly UV, gusts, days 11+) stays from the blend so nothing is left empty.
 */
object IpmaOverlay {

    fun apply(blend: Forecast, entries: List<IpmaEntry>, zone: ZoneId): Forecast {
        val hours = entries.filter { it.periodId == 1 || it.periodId == 3 }
            .mapNotNull { e -> time(e.forecastTime, zone)?.let { it to e } }
        if (hours.isEmpty()) return blend

        fun ipmaFor(t: Instant): IpmaEntry? {
            val (time, e) = hours.minByOrNull { abs(Duration.between(it.first, t).seconds) } ?: return null
            val window = if (e.periodId == 1) 0L else 3600L // a 3-hourly row also stands for the hour either side
            return e.takeIf { abs(Duration.between(time, t).seconds) <= window }
        }

        val hourly = blend.hourly.map { h -> ipmaFor(h.time)?.let { overlay(h, it) } ?: h }
        val days = entries.filter { it.periodId == 24 }
            .mapNotNull { e -> runCatching { LocalDateTime.parse(e.forecastTime).toLocalDate() }.getOrNull()?.let { it to e } }
            .toMap()
        val daily = blend.daily.map { d -> days[d.date]?.let { overlay(d, it) } ?: d }
        val current = hourly.minByOrNull { abs(Duration.between(it.time, blend.fetchedAt).seconds) }
            ?.takeIf { ipmaFor(it.time) != null }
            ?.let { h ->
                blend.current.copy(
                    temperatureC = h.temperatureC,
                    condition = h.condition,
                    apparentTemperatureC = h.apparentTemperatureC,
                    relativeHumidity = h.relativeHumidity,
                    dewPointC = h.dewPointC,
                    windSpeedKmh = h.windSpeedKmh,
                    windDirectionDeg = h.windDirectionDeg,
                )
            } ?: blend.current
        return blend.copy(modelId = IPMA_MODEL_ID, hourly = hourly, daily = daily, current = current)
    }

    private fun overlay(h: HourlyForecast, e: IpmaEntry): HourlyForecast {
        val t = e.tempMean.num() ?: h.temperatureC
        val rh = e.humidity.num()
        val condition = e.weatherTypeId?.let { condition(it, e.precipitationIntensity) } ?: h.condition
        return h.copy(
            temperatureC = t,
            condition = condition,
            precipitationProbability = e.precipitationProbability.num()?.roundToInt() ?: h.precipitationProbability,
            // IPMA has no amounts: keep the models' mm only where IPMA also says it rains.
            precipitationMm = if (condition.isPrecipitation) h.precipitationMm else 0.0,
            apparentTemperatureC = e.utci.num() ?: h.apparentTemperatureC,
            relativeHumidity = rh?.roundToInt() ?: h.relativeHumidity,
            dewPointC = rh?.let { Units.dewPoint(t, it) } ?: h.dewPointC,
            windSpeedKmh = e.windSpeed.num() ?: h.windSpeedKmh,
            windDirectionDeg = direction(e.windDirection) ?: h.windDirectionDeg,
            temperatureSpreadC = null,
        )
    }

    private fun overlay(d: DailyForecast, e: IpmaEntry): DailyForecast = d.copy(
        minC = e.tempMin.num() ?: d.minC,
        maxC = e.tempMax.num() ?: d.maxC,
        condition = e.weatherTypeId?.let { condition(it, e.precipitationIntensity) } ?: d.condition,
        precipitationProbability = e.precipitationProbability.num()?.roundToInt() ?: d.precipitationProbability,
        uvIndexMax = e.uvIndex.num() ?: d.uvIndexMax,
        temperatureSpreadC = null,
    )

    private fun time(value: String, zone: ZoneId): Instant? =
        runCatching { LocalDateTime.parse(value).atZone(zone).toInstant() }.getOrNull()

    /** "-99" (and similar) is IPMA's code for "no data". */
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

    /** IPMA weather types (weather-type-classe.json) and precipitation intensity → app condition. */
    fun condition(type: Int, intensity: Int? = null): WeatherCondition = when (type) {
        1, 22 -> WeatherCondition.CLEAR // 22 = frost (clear sky)
        2 -> WeatherCondition.MOSTLY_CLEAR
        3, 5, 25 -> WeatherCondition.PARTLY_CLOUDY // 5 = high clouds
        4, 24, 27 -> WeatherCondition.CLOUDY
        15 -> WeatherCondition.DRIZZLE
        7, 10, 13 -> WeatherCondition.LIGHT_RAIN // "fraca"
        8, 11, 14 -> WeatherCondition.HEAVY_RAIN // "forte"
        6, 9, 12 -> when (intensity) { // rain / showers, intensity given apart
            1 -> WeatherCondition.LIGHT_RAIN
            3 -> WeatherCondition.HEAVY_RAIN
            else -> WeatherCondition.RAIN
        }
        16, 17, 26 -> WeatherCondition.FOG
        18, 28 -> WeatherCondition.SNOW
        21, 29, 30 -> WeatherCondition.SLEET // 21 = hail
        19, 20, 23 -> WeatherCondition.THUNDERSTORM
        else -> WeatherCondition.CLOUDY
    }
}

/** Finds the IPMA location for a place and downloads its forecast. */
@Singleton
class IpmaClient @Inject constructor(private val api: IpmaApi) {

    private val mutex = Mutex()
    private var locations: List<IpmaLocation>? = null

    /** IPMA's forecast for the nearest IPMA location, or null outside Portugal (farther than [MAX_DISTANCE_KM]). */
    suspend fun forecastFor(lat: Double, lon: Double): Pair<List<IpmaEntry>, ZoneId>? {
        val nearest = locations()
            .minByOrNull { distanceKm(lat, lon, it.latitude.toDouble(), it.longitude.toDouble()) }
            ?.takeIf { distanceKm(lat, lon, it.latitude.toDouble(), it.longitude.toDouble()) <= MAX_DISTANCE_KM }
            ?: return null
        // The Azores (region 3) have their own time zone; mainland Portugal and Madeira follow Lisbon.
        val zone = if (nearest.regionId == 3) ZoneId.of("Atlantic/Azores") else ZoneId.of("Europe/Lisbon")
        return api.aggregate(nearest.locationId) to zone
    }

    private suspend fun locations(): List<IpmaLocation> = mutex.withLock {
        locations ?: api.locations().also { locations = it }
    }

    companion object {
        /** IPMA has a location in every municipality; farther than this, the place is not in Portugal. */
        const val MAX_DISTANCE_KM = 15.0

        internal fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * asin(sqrt(a))
        }
    }
}

