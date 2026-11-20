package pt.ceu.app.domain.model

/**
 * Fontes de dados. Para acrescentar uma (ex. IPMA, MET Norway): nova entrada aqui,
 * uma implementação de WeatherProvider e um @Binds @IntoMap em ProviderModule. A UI não muda.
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

/** Um modelo numérico disponível numa fonte (ex. ECMWF IFS na Open-Meteo, GFS na Windy). */
data class WeatherModel(
    val source: ForecastSource,
    val id: String,
    val displayName: String,
    /** Nota curta sobre cobertura/resolução, mostrada no seletor. */
    val coverage: String? = null,
)

data class SourceAvailability(
    val source: ForecastSource,
    val models: List<WeatherModel>,
    /** Falso quando falta configuração (ex. chave da Windy). */
    val isConfigured: Boolean,
)
