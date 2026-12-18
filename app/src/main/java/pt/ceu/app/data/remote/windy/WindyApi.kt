package pt.ceu.app.data.remote.windy

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Windy Point Forecast API v2 — https://api.windy.com/point-forecast/docs
 * Base URL: https://api.windy.com/
 *
 * The response has "ts" (ms), "units" and one series per parameter with the level suffix,
 * e.g. "temp-surface", "wind_u-surface", "past3hprecip-surface". It is kept as a JsonObject
 * because the keys depend on the parameters and the model.
 */
interface WindyApi {
    @POST("api/point-forecast/v2")
    suspend fun pointForecast(@Body request: WindyRequest): JsonObject
}

@Serializable
data class WindyRequest(
    val lat: Double,
    val lon: Double,
    val model: String,
    val parameters: List<String>,
    val levels: List<String> = listOf("surface"),
    val key: String,
)

object WindyParameters {
    /** Full set; not every model has all of them. */
    val FULL = listOf(
        "temp", "dewpoint", "rh", "pressure",
        "precip", "convPrecip", "ptype", "cape",
        "wind", "windGust",
        "lclouds", "mclouds", "hclouds",
    )

    /** Minimal set, used if the model rejects a parameter from the full set. */
    val CORE = listOf(
        "temp", "dewpoint", "rh", "pressure",
        "precip", "wind", "windGust",
        "lclouds", "mclouds", "hclouds",
    )
}
