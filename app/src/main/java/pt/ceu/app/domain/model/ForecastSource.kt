package pt.ceu.app.domain.model

/**
 * Data sources. To add one (e.g. MET Norway): a new entry here,
 * a WeatherProvider implementation and a @Binds @IntoMap in DataModule. The UI does not change.
 */
enum class ForecastSource(
    val displayName: String,
    val requiresApiKey: Boolean,
    val attribution: String,
    val attributionUrl: String,
) {
    OPEN_METEO(
        displayName = "Open-Meteo",
        requiresApiKey = false,
        attribution = "Dados meteorológicos por Open-Meteo.com, licença CC BY 4.0. " +
            "Pesquisa de localidades por Open-Meteo Geocoding (dados GeoNames).",
        attributionUrl = "https://open-meteo.com/",
    ),
    WINDY(
        displayName = "Windy",
        requiresApiKey = true,
        attribution = "Previsão fornecida pela Windy.com Point Forecast API.",
        attributionUrl = "https://www.windy.com/",
    ),
    IPMA(
        displayName = "IPMA",
        requiresApiKey = false,
        attribution = "Previsão do Instituto Português do Mar e da Atmosfera (IPMA), dados abertos.",
        attributionUrl = "https://www.ipma.pt/",
    ),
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
