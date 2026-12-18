package pt.ceu.app.domain.model

import pt.ceu.app.domain.i18n.tr

/** Data source. The app shows only IPMA's forecast; the provider abstraction stays for tests and future sources. */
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
