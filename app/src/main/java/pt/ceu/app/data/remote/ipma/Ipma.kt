package pt.ceu.app.data.remote.ipma

import pt.ceu.app.domain.i18n.tr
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
 * IPMA — Portuguese Institute for Sea and Atmosphere (open data, no key).
 * Base URL: https://api.ipma.pt/
 *
 * - Locations: 35 district capitals and islands (distrits-islands.json).
 * - Aggregated forecast per location: hourly (idPeriodo 1, ~3 days), 3-hourly (idPeriodo 3)
 *   and daily (idPeriodo 24, 10 days). Values are strings; "-99" means no data.
 * - No precipitation amounts, only probability.
 */
interface IpmaApi {
    @GET("open-data/distrits-islands.json")
    suspend fun locations(): IpmaLocations

    @GET("public-data/forecast/aggregate/{id}.json")
    suspend fun aggregate(@Path("id") locationId: Int): List<IpmaEntry>
}

@Serializable
data class IpmaLocations(val data: List<IpmaLocation> = emptyList())

@Serializable
data class IpmaLocation(
    @SerialName("globalIdLocal") val locationId: Int,
    @SerialName("local") val name: String,
    val latitude: String,
    val longitude: String,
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
    val utci: String? = null,
    @SerialName("iUv") val uvIndex: String? = null,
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
            .filter { it.periodId == 1 || it.periodId == 3 }
            .mapNotNull { e -> hour(e, latitude, longitude, zone) }
            .distinctBy { it.time }
            .sortedBy { it.time }
        if (all.isEmpty()) throw WeatherError.BadResponse(IllegalStateException("IPMA returned no hourly forecast"))

        val currentIndex = all.indices.minBy { abs(Duration.between(all[it].time, now).seconds) }
        val end = now.plus(Duration.ofHours(hourlyHours))
        val hourly = all.drop(currentIndex).filter { it.time.isBefore(end) }

        val daily = entries
            .filter { it.periodId == 24 }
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
        val time = parseTime(e.forecastTime, zone) ?: return null
        val t = e.tempMean.num() ?: return null
        val rh = e.humidity.num()
        return HourlyForecast(
            time = time,
            temperatureC = t,
            condition = condition(e.weatherTypeId),
            isDay = SunCalculator.isDaylight(time, lat, lon, zone),
            precipitationProbability = e.precipitationProbability.num()?.roundToInt(),
            apparentTemperatureC = e.utci.num(),
            relativeHumidity = rh?.roundToInt(),
            dewPointC = rh?.let { Units.dewPoint(t, it) },
            windSpeedKmh = e.windSpeed.num(),
            windDirectionDeg = direction(e.windDirection),
        )
    }

    private fun day(e: IpmaEntry, hours: List<HourlyForecast>, lat: Double, lon: Double, zone: ZoneId): DailyForecast? {
        val date = runCatching { LocalDateTime.parse(e.forecastTime).toLocalDate() }.getOrNull() ?: return null
        val min = e.tempMin.num() ?: return null
        val max = e.tempMax.num() ?: return null
        val sun = SunCalculator.sunTimes(date, lat, lon)
        val dayHours = hours.filter { it.time.atZone(zone).toLocalDate() == date }
        return DailyForecast(
            date = date,
            minC = min,
            maxC = max,
            condition = condition(e.weatherTypeId),
            precipitationProbability = e.precipitationProbability.num()?.roundToInt(),
            sunrise = sun.sunrise,
            sunset = sun.sunset,
            uvIndexMax = e.uvIndex.num(),
            windSpeedMaxKmh = dayHours.mapNotNull { it.windSpeedKmh }.maxOrNull(),
        )
    }

    private fun parseTime(value: String, zone: ZoneId): Instant? =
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

    companion object {
        const val MODEL_ID = "ipma"

        /** IPMA weather types (weather-type-classe.json) → app condition. */
        fun condition(id: Int?): WeatherCondition = when (id) {
            1, 22 -> WeatherCondition.CLEAR // 22 = frost (clear sky)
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

    // A getter, so names follow the interface language.
    override val models get() = listOf(
        WeatherModel(source, IpmaMapper.MODEL_ID, "IPMA", tr("Portugal: horária até 3 dias, diária até 10 dias", "Portugal: hourly up to 3 days, daily up to 10 days")),
    )

    private val mutex = Mutex()
    private var locations: List<IpmaLocation>? = null

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast =
        safeApiCall {
            val nearest = locations()
                .minByOrNull { distanceKm(lat, lon, it.latitude.toDouble(), it.longitude.toDouble()) }
                ?: throw WeatherError.BadResponse(IllegalStateException("IPMA location list is empty"))
            if (distanceKm(lat, lon, nearest.latitude.toDouble(), nearest.longitude.toDouble()) > MAX_DISTANCE_KM) {
                throw WeatherError.OutsideCoverage(source.displayName)
            }
            // The Azores have their own time zone; mainland Portugal and Madeira follow Lisbon time.
            val zone = if (nearest.longitude.toDouble() < -20.0) ZoneId.of("Atlantic/Azores") else ZoneId.of("Europe/Lisbon")
            mapper.map(api.aggregate(nearest.locationId), lat, lon, zone, Instant.now())
        }

    private suspend fun locations(): List<IpmaLocation> = mutex.withLock {
        locations ?: api.locations().data.also { locations = it }
    }

    companion object {
        /** IPMA locations are district capitals; beyond this distance the forecast no longer represents the place. */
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
