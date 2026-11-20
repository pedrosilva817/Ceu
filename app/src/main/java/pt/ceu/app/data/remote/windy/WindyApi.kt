package pt.ceu.app.data.remote.windy

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Windy Point Forecast API v2 — https://api.windy.com/point-forecast/docs
 * Base URL: https://api.windy.com/
 *
 * A resposta tem "ts" (ms), "units" e uma série por parâmetro com o sufixo do nível,
 * ex. "temp-surface", "wind_u-surface", "past3hprecip-surface". Fica como JsonObject
 * porque as chaves dependem dos parâmetros e do modelo.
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
    /** Conjunto completo; nem todos os modelos têm todos. */
    val FULL = listOf(
        "temp", "dewpoint", "rh", "pressure",
        "precip", "convPrecip", "ptype", "cape",
        "wind", "windGust",
        "lclouds", "mclouds", "hclouds",
    )

    /** Conjunto mínimo, usado se o modelo rejeitar algum parâmetro do conjunto completo. */
    val CORE = listOf(
        "temp", "dewpoint", "rh", "pressure",
        "precip", "wind", "windGust",
        "lclouds", "mclouds", "hclouds",
    )
}
