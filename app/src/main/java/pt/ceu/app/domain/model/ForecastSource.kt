package pt.ceu.app.domain.model

import pt.ceu.app.domain.i18n.tr

/**
 * Data source. The app shows a single forecast: the Open-Meteo blend of several models.
 * The provider abstraction stays so another source could be added later.
 */
enum class ForecastSource(
    val displayName: String,
    val requiresApiKey: Boolean,
    private val attributionPt: String,
    private val attributionEn: String,
    val attributionUrl: String,
) {
    OPEN_METEO(
        displayName = "Open-Meteo",
        requiresApiKey = false,
        attributionPt = "Dados meteorológicos por Open-Meteo.com, licença CC BY 4.0. " +
            "Pesquisa de localidades por Open-Meteo Geocoding (dados GeoNames).",
        attributionEn = "Weather data by Open-Meteo.com, CC BY 4.0 licence. " +
            "Place search by Open-Meteo Geocoding (GeoNames data).",
        attributionUrl = "https://open-meteo.com/",
    );

    val attribution: String get() = tr(attributionPt, attributionEn)
}

/** Id of the forecast that puts IPMA's official forecast over the blend (Settings › IPMA forecast). */
const val IPMA_MODEL_ID = "ipma"

/** A numerical model available from a source (the Open-Meteo blend). */
data class WeatherModel(
    val source: ForecastSource,
    val id: String,
    val displayName: String,
    /** Short note on coverage/resolution, shown in the picker. */
    val coverage: String? = null,
)

data class SourceAvailability(
    val source: ForecastSource,
    val models: List<WeatherModel>,
    /** False when configuration is missing (e.g. an API key). */
    val isConfigured: Boolean,
)
