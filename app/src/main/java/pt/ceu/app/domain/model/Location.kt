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
    /** Null if unknown; sources that return a time zone (Open-Meteo) do not need it. */
    val timeZone: ZoneId?,
    val isDeviceLocation: Boolean,
    val sortOrder: Int,
) {
    /** Cache key: coordinates rounded to ~100 m. */
    val cacheKey: String
        get() = String.format(Locale.ROOT, "%.3f,%.3f", latitude, longitude)
}

/** Place search result. */
data class PlaceSuggestion(
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val timeZone: ZoneId?,
)
