package pt.ceu.app.domain.model

import java.time.ZoneId
import java.util.Locale

data class SavedLocation(
    val id: Long,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    /** Nulo se desconhecido; as fontes que devolvem fuso (Open-Meteo) não precisam dele. */
    val timeZone: ZoneId?,
    val isDeviceLocation: Boolean,
    val sortOrder: Int,
) {
    /** Chave da cache: coordenadas arredondadas a ~100 m. */
    val cacheKey: String
        get() = String.format(Locale.ROOT, "%.3f,%.3f", latitude, longitude)
}

/** Resultado da pesquisa de localidades. */
data class PlaceSuggestion(
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZone: ZoneId?,
)
