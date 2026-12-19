package pt.ceu.app.data.remote.openmeteo

import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pt.ceu.app.domain.model.AirQuality
import pt.ceu.app.domain.model.AqiHour
import pt.ceu.app.domain.model.Pollen
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Open-Meteo air quality (Copernicus CAMS), free and without a key.
 * Base URL: https://air-quality-api.open-meteo.com/ — pollen only covers Europe.
 */
interface AirQualityApi {
    @GET("v1/air-quality")
    suspend fun airQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "european_aqi,us_aqi,pm2_5,pm10",
        @Query("hourly") hourly: String = "european_aqi,us_aqi,alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen",
        @Query("forecast_days") forecastDays: Int = 2,
        @Query("timeformat") timeFormat: String = "unixtime",
    ): AirQualityResponse
}

@Serializable
data class AirQualityResponse(
    val current: Current? = null,
    val hourly: Hourly? = null,
) {
    @Serializable
    data class Current(
        val time: Long,
        @SerialName("european_aqi") val europeanAqi: Double? = null,
        @SerialName("us_aqi") val usAqi: Double? = null,
        @SerialName("pm2_5") val pm25: Double? = null,
        val pm10: Double? = null,
    )

    @Serializable
    data class Hourly(
        val time: List<Long> = emptyList(),
        @SerialName("european_aqi") val europeanAqi: List<Double?> = emptyList(),
        @SerialName("us_aqi") val usAqi: List<Double?> = emptyList(),
        @SerialName("alder_pollen") val alder: List<Double?> = emptyList(),
        @SerialName("birch_pollen") val birch: List<Double?> = emptyList(),
        @SerialName("grass_pollen") val grass: List<Double?> = emptyList(),
        @SerialName("mugwort_pollen") val mugwort: List<Double?> = emptyList(),
        @SerialName("olive_pollen") val olive: List<Double?> = emptyList(),
        @SerialName("ragweed_pollen") val ragweed: List<Double?> = emptyList(),
    )
}

object AirQualityMapper {

    /** Null when there is no current index. */
    fun map(response: AirQualityResponse, now: Instant): AirQuality? {
        val current = response.current ?: return null
        val aqi = current.europeanAqi?.roundToInt() ?: return null
        val h = response.hourly
        val next = h?.time.orEmpty().indices.filter { i ->
            val t = Instant.ofEpochSecond(h!!.time[i])
            t.plus(Duration.ofHours(1)).isAfter(now)
        }.take(24)
        val hourly = next.mapNotNull { i ->
            h!!.europeanAqi.getOrNull(i)?.let { AqiHour(Instant.ofEpochSecond(h.time[i]), it.roundToInt(), h.usAqi.getOrNull(i)?.roundToInt()) }
        }
        fun max(vararg columns: List<Double?>): Double? =
            columns.flatMap { c -> next.mapNotNull { c.getOrNull(it) } }.maxOrNull()
        val pollen = h?.let {
            val trees = max(it.alder, it.birch, it.olive)
            val grasses = max(it.grass)
            val weeds = max(it.mugwort, it.ragweed)
            if (trees == null && grasses == null && weeds == null) null
            else Pollen(trees ?: 0.0, grasses ?: 0.0, weeds ?: 0.0)
        }
        return AirQuality(
            time = Instant.ofEpochSecond(current.time),
            europeanAqi = aqi,
            usAqi = current.usAqi?.roundToInt(),
            pm25 = current.pm25,
            pm10 = current.pm10,
            hourly = hourly,
            pollen = pollen,
        )
    }
}
