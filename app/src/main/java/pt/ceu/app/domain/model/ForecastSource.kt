package pt.ceu.app.domain.model

import pt.ceu.app.domain.i18n.tr

/**
 * Data source. The app shows IPMA's forecast; places IPMA does not cover (outside Portugal) get
 * Open-Meteo's forecast instead.
 */
enum class ForecastSource(
    val displayName: String,
    val requiresApiKey: Boolean,
    private val attributionPt: String,
    private val attributionEn: String,
    val attributionUrl: String,
) {
    IPMA(
        displayName = "IPMA",
        requiresApiKey = false,
        attributionPt = "Previsão do IPMA (Instituto Português do Mar e da Atmosfera), dados abertos.",
        attributionEn = "Forecast by IPMA (Portuguese Institute for Sea and Atmosphere), open data.",
        attributionUrl = "https://www.ipma.pt/",
    ),
    OPEN_METEO(
        displayName = "Open-Meteo",
        requiresApiKey = false,
        attributionPt = "Previsão fora de Portugal e pesquisa de localidades por Open-Meteo.com (dados GeoNames na pesquisa), licença CC BY 4.0.",
        attributionEn = "Forecast outside Portugal and place search by Open-Meteo.com (GeoNames data for search), CC BY 4.0 licence.",
        attributionUrl = "https://open-meteo.com/",
    );

    val attribution: String get() = tr(attributionPt, attributionEn)
}

/** A forecast available from a source. */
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
