package pt.ceu.app.domain.model

import pt.ceu.app.domain.i18n.tr

/**
 * Data sources. To add one (e.g. MET Norway): a new entry here,
 * a WeatherProvider implementation and a @Binds @IntoMap in DataModule. The UI does not change.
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
    ),
    WINDY(
        displayName = "Windy",
        requiresApiKey = true,
        attributionPt = "Previsão fornecida pela Windy.com Point Forecast API.",
        attributionEn = "Forecast provided by the Windy.com Point Forecast API.",
        attributionUrl = "https://www.windy.com/",
    ),
    IPMA(
        displayName = "IPMA",
        requiresApiKey = false,
        attributionPt = "Previsão do Instituto Português do Mar e da Atmosfera (IPMA), dados abertos.",
        attributionEn = "Forecast by the Portuguese Institute for Sea and Atmosphere (IPMA), open data.",
        attributionUrl = "https://www.ipma.pt/",
    );

    val attribution: String get() = tr(attributionPt, attributionEn)
}

/** A numerical model available from a source (e.g. the Open-Meteo blend, GFS on Windy). */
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
    /** False when configuration is missing (e.g. the Windy key). */
    val isConfigured: Boolean,
)
