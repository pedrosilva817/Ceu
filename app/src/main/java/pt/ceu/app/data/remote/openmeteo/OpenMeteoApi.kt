package pt.ceu.app.data.remote.openmeteo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.GET
import retrofit2.http.Query

/** https://open-meteo.com/en/docs — no key. Base URL: https://api.open-meteo.com/ */
interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun forecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("models") models: String,
        @Query("current") current: String = CURRENT_VARS,
        @Query("hourly") hourly: String = HOURLY_VARS,
        @Query("daily") daily: String = DAILY_VARS,
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 10,
        @Query("timeformat") timeFormat: String = "unixtime",
        @Query("wind_speed_unit") windSpeedUnit: String = "kmh",
        @Query("precipitation_unit") precipitationUnit: String = "mm",
        @Query("temperature_unit") temperatureUnit: String = "celsius",
    ): OpenMeteoResponse

    /** Current temperature and weather from several models at once (keys end in _<model>). */
    @GET("v1/forecast")
    suspend fun currentByModel(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("models") models: String,
        @Query("current") current: String = "temperature_2m,weather_code",
        @Query("timezone") timezone: String = "auto",
    ): JsonObject

    companion object {
        const val CURRENT_VARS =
            "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
                "weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m"
        const val HOURLY_VARS =
            "temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature," +
                "precipitation_probability,precipitation,weather_code,pressure_msl,cloud_cover," +
                "visibility,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,is_day"
        const val DAILY_VARS =
            "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max," +
                "precipitation_sum,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max"
    }
}

/**
 * Sections are kept as JsonObject because, in a multi-model request, each variable carries the
 * model suffix (e.g. "temperature_2m_gfs_seamless"). The mapper resolves that.
 */
@Serializable
data class OpenMeteoResponse(
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int = 0,
    val current: JsonObject? = null,
    val hourly: JsonObject? = null,
    val daily: JsonObject? = null,
)
