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
import pt.ceu.app.domain.util.suspendRunCatching
import pt.ceu.app.data.remote.safeApiCall
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.DailyForecast
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.HourlyForecast
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.model.WeatherWarning
import pt.ceu.app.domain.provider.WeatherProvider
import pt.ceu.app.domain.util.DaySummary
import pt.ceu.app.domain.util.SunCalculator
import pt.ceu.app.domain.util.Units
import pt.ceu.app.domain.util.toCurrent
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * IPMA — Instituto Português do Mar e da Atmosfera (open data, no key). Base URL https://api.ipma.pt/
 *
 * - 423 locations: every municipality, plus islands and beaches (forecast/locations.json).
 * - Aggregated forecast per location: hourly (idPeriodo 1, ~3 days), 3-hourly (idPeriodo 3, to
 *   day 6) and daily (idPeriodo 24, 10 days). Values are strings; "-99" means no data.
 * - Gives a chance, a weather type and an intensity of precipitation, but no amounts (mm),
 *   pressure, visibility or gusts.
 * - Weather warnings (yellow, orange, red) per warning area, usually a district
 *   (open-data/forecast/warnings/warnings_www.json); each location says which area it is in.
 */
interface IpmaApi {
    @GET("public-data/forecast/locations.json")
    suspend fun locations(): List<IpmaLocation>

    @GET("public-data/forecast/aggregate/{id}.json")
    suspend fun aggregate(@Path("id") locationId: Int): List<IpmaEntry>

    @GET("open-data/forecast/warnings/warnings_www.json")
    suspend fun warnings(): List<IpmaWarning>
}

/** One warning: a type of weather in one area, from [startTime] to [endTime] (local times). */
@Serializable
data class IpmaWarning(
    @SerialName("idAreaAviso") val area: String,
    /** "Precipitação", "Vento", "Agitação Marítima", "Nevoeiro", "Tempo Frio", "Tempo Quente", "Neve", "Trovoada". */
    @SerialName("awarenessTypeName") val type: String,
    /** "green", "yellow", "orange" or "red". */
    @SerialName("awarenessLevelID") val level: String,
    val startTime: String,
    val endTime: String,
    val text: String = "",
)

@Serializable
data class IpmaLocation(
    @SerialName("globalIdLocal") val locationId: Int,
    @SerialName("local") val name: String = "",
    val latitude: String,
    val longitude: String,
    /** 1 mainland, 2 Madeira, 3 Azores. */
    @SerialName("idRegiao") val regionId: Int = 1,
    /** The warning area the location belongs to ("PTO" for Porto). */
    @SerialName("idAreaAviso") val warningArea: String? = null,
    @SerialName("idDistrito") val districtId: Int? = null,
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
    /** Chance of precipitation in the 3 hours ending at this time; hourly rows only have it every 3 h. */
    @SerialName("probabilidadePrecipita") val precipitationProbability: String? = null,
    @SerialName("idTipoTempo") val weatherTypeId: Int? = null,
    /** 0 none, 1 weak, 2 moderate, 3 strong. */
    @SerialName("idIntensidadePrecipita") val precipitationIntensity: Int? = null,
    @SerialName("idFfxVento") val windClass: Int? = null,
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
    ): Forecast {
        val rows = entries
            .filter { it.periodId == 1 || it.periodId == 3 }
            .mapNotNull { e -> time(e.forecastTime, zone)?.let { it to e } }
            .distinctBy { it.first }
            .sortedBy { it.first }
        val all = rows.mapIndexed { i, (time, e) -> hour(time, e, chance(rows, i), latitude, longitude, zone) }
            .filterNotNull()
        if (all.isEmpty()) throw WeatherError.BadResponse(IllegalStateException("IPMA returned no hourly forecast"))

        val today = now.atZone(zone).toLocalDate()
        val daily = entries
            .filter { it.periodId == 24 }
            .mapNotNull { e -> day(e, all, latitude, longitude, zone) }
            .distinctBy { it.date }
            .sortedBy { it.date }
            .filter { !it.date.isBefore(today) }
            .take(10)

        val currentIndex = all.indices.minBy { abs(Duration.between(all[it].time, now).seconds) }
        val forecast = Forecast(
            latitude = latitude,
            longitude = longitude,
            source = ForecastSource.IPMA,
            modelId = MODEL_ID,
            timeZone = zone,
            fetchedAt = now,
            current = all[currentIndex].toCurrent(),
            hourly = all,
            daily = daily,
        )
        // The day summary looks at all of today's waking hours, including those already past.
        return DaySummary.apply(forecast).copy(hourly = all.drop(currentIndex))
    }

    /**
     * Hourly rows carry the chance only every 3 hours, for the 3 hours ending then: an hour without
     * it takes the value of the next row that has one, within 3 hours.
     */
    private fun chance(rows: List<Pair<Instant, IpmaEntry>>, index: Int): Int? {
        val start = rows[index].first
        return rows.asSequence().drop(index)
            .takeWhile { Duration.between(start, it.first) < Duration.ofHours(3) }
            .firstNotNullOfOrNull { it.second.precipitationProbability.num() }
            ?.roundToInt()
    }

    private fun hour(time: Instant, e: IpmaEntry, chance: Int?, lat: Double, lon: Double, zone: ZoneId): HourlyForecast? {
        val t = e.tempMean.num() ?: return null
        val rh = e.humidity.num()
        return HourlyForecast(
            time = time,
            temperatureC = t,
            condition = condition(e.weatherTypeId, e.precipitationIntensity),
            isDay = SunCalculator.isDaylight(time, lat, lon, zone),
            precipitationProbability = chance,
            apparentTemperatureC = e.utci.num(),
            relativeHumidity = rh?.roundToInt(),
            dewPointC = rh?.let { Units.dewPoint(t, it) },
            windSpeedKmh = e.windSpeed.num(),
            windDirectionDeg = direction(e.windDirection),
            stepHours = if (e.periodId == 3) 3 else 1,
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
            condition = condition(e.weatherTypeId, e.precipitationIntensity),
            precipitationProbability = e.precipitationProbability.num()?.roundToInt(),
            sunrise = sun.sunrise,
            sunset = sun.sunset,
            uvIndexMax = e.uvIndex.num(),
            windSpeedMaxKmh = dayHours.mapNotNull { it.windSpeedKmh }.maxOrNull(),
            precipitationIntensity = e.precipitationIntensity?.takeIf { it in 1..3 },
            windClass = e.windClass?.takeIf { it in 1..4 },
        )
    }

    /** The area's warnings that are not green and not over yet, the most serious first. */
    fun warnings(all: List<IpmaWarning>, area: String, zone: ZoneId, now: Instant): List<WeatherWarning> =
        all.asSequence()
            .filter { it.area == area }
            .mapNotNull { w ->
                val level = when (w.level.lowercase()) {
                    "yellow" -> WarningLevel.YELLOW
                    "orange" -> WarningLevel.ORANGE
                    "red" -> WarningLevel.RED
                    else -> return@mapNotNull null
                }
                val start = time(w.startTime, zone) ?: return@mapNotNull null
                val end = time(w.endTime, zone) ?: return@mapNotNull null
                if (!end.isAfter(now)) return@mapNotNull null
                WeatherWarning(level, w.type.trim(), start, end, w.text.trim())
            }
            .sortedWith(compareByDescending<WeatherWarning> { it.level }.thenBy { it.start })
            .toList()

    private fun time(value: String, zone: ZoneId): Instant? =
        runCatching { LocalDateTime.parse(value).atZone(zone).toInstant() }.getOrNull()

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

        /**
         * IPMA weather types (open-data/weather-type-classe.json) and precipitation intensity → icon.
         * Types that already say the intensity ("fraca", "forte") use it; the generic rain types
         * (6, 9, 12) take it from idIntensidadePrecipita (1 weak, 2 moderate, 3 strong).
         */
        fun condition(type: Int?, intensity: Int? = null): WeatherCondition = when (type) {
            1, 22 -> WeatherCondition.CLEAR // 22 = frost (clear sky)
            2 -> WeatherCondition.MOSTLY_CLEAR
            3, 5, 25 -> WeatherCondition.PARTLY_CLOUDY // 5 = high clouds, 25 = spells of thick cloud
            4, 24, 27 -> WeatherCondition.CLOUDY
            15 -> WeatherCondition.DRIZZLE
            7, 13 -> WeatherCondition.LIGHT_RAIN // "aguaceiros/chuva fracos", "períodos de chuva fraca"
            10 -> WeatherCondition.LIGHT_RAIN // "chuva fraca ou chuvisco"
            8, 11, 14 -> WeatherCondition.HEAVY_RAIN // "forte"
            6, 9, 12 -> when (intensity) {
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
}

/** "-99" (and similar) is IPMA's code for "no data". */
private fun String?.num(): Double? = this?.toDoubleOrNull()?.takeIf { it > -90.0 }

/**
 * The app's forecast: IPMA only. A place with no IPMA location within [MAX_DISTANCE_KM] is outside
 * Portugal and gets [WeatherError.OutsideCoverage]. The warnings in force for the place's warning
 * area come with the forecast; if they fail to load, the forecast still shows.
 */
@Singleton
class IpmaProvider @Inject constructor(
    private val api: IpmaApi,
    private val mapper: IpmaMapper,
) : WeatherProvider {

    override val source = ForecastSource.IPMA

    // A getter, so the note follows the interface language.
    override val models get() = listOf(
        WeatherModel(source, IpmaMapper.MODEL_ID, "IPMA", tr("Portugal continental, Madeira e Açores", "Mainland Portugal, Madeira and the Azores")),
    )

    private val mutex = Mutex()
    private var locations: List<IpmaLocation>? = null

    override suspend fun getForecast(lat: Double, lon: Double, model: WeatherModel, timeZone: ZoneId?): Forecast =
        safeApiCall {
            val nearest = locations()
                .minByOrNull { distanceKm(lat, lon, it.latitude.toDouble(), it.longitude.toDouble()) }
                ?: throw WeatherError.BadResponse(IllegalStateException("IPMA location list is empty"))
            if (distanceKm(lat, lon, nearest.latitude.toDouble(), nearest.longitude.toDouble()) > MAX_DISTANCE_KM) {
                throw WeatherError.OutsideCoverage()
            }
            // The Azores have their own time zone; mainland Portugal and Madeira follow Lisbon time.
            val zone = if (nearest.regionId == 3) ZoneId.of("Atlantic/Azores") else ZoneId.of("Europe/Lisbon")
            val now = Instant.now()
            val forecast = mapper.map(api.aggregate(nearest.locationId), lat, lon, zone, now)
            val warnings = nearest.warningArea?.let { area ->
                suspendRunCatching { mapper.warnings(api.warnings(), area, zone, now) }.getOrNull()
            }.orEmpty()
            forecast.copy(warnings = warnings)
        }

    private suspend fun locations(): List<IpmaLocation> = mutex.withLock {
        locations ?: api.locations().also { locations = it }
    }

    /**
     * The places IPMA forecasts for (the same list as IPMA's own app), matched by name without
     * minding accents or capitals: names starting with the text first, then names containing it.
     */
    suspend fun searchPlaces(query: String, limit: Int = 25): List<PlaceSuggestion> = safeApiCall {
        val q = plain(query)
        if (q.isEmpty()) return@safeApiCall emptyList()
        locations()
            .map { it to plain(it.name) }
            .filter { (_, name) -> name.contains(q) }
            .sortedWith(compareBy({ !it.second.startsWith(q) && !it.second.contains(" $q") }, { it.second }))
            .take(limit)
            .map { (l, _) ->
                PlaceSuggestion(
                    name = l.name,
                    region = districtName(l.districtId),
                    country = "Portugal",
                    latitude = l.latitude.toDouble(),
                    longitude = l.longitude.toDouble(),
                    timeZone = if (l.regionId == 3) ZoneId.of("Atlantic/Azores") else ZoneId.of("Europe/Lisbon"),
                )
            }
    }

    companion object {
        /** Lower case without accents, for matching names. */
        internal fun plain(text: String): String =
            java.text.Normalizer.normalize(text.trim().lowercase(), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")

        /** IPMA's district and island numbers. */
        internal fun districtName(id: Int?): String? = when (id) {
            1 -> "Aveiro"; 2 -> "Beja"; 3 -> "Braga"; 4 -> "Bragança"; 5 -> "Castelo Branco"
            6 -> "Coimbra"; 7 -> "Évora"; 8 -> "Faro"; 9 -> "Guarda"; 10 -> "Leiria"
            11 -> "Lisboa"; 12 -> "Portalegre"; 13 -> "Porto"; 14 -> "Santarém"; 15 -> "Setúbal"
            16 -> "Viana do Castelo"; 17 -> "Vila Real"; 18 -> "Viseu"
            31 -> "Madeira"; 32 -> "Porto Santo"
            41 -> "Santa Maria"; 42 -> "São Miguel"; 43 -> "Terceira"; 44 -> "Graciosa"; 45 -> "São Jorge"
            46 -> "Pico"; 47 -> "Faial"; 48 -> "Flores"; 49 -> "Corvo"
            else -> null
        }

        /** IPMA has a location in every municipality; farther than this from all of them is outside Portugal. */
        const val MAX_DISTANCE_KM = 25.0

        internal fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * asin(sqrt(a))
        }
    }
}
