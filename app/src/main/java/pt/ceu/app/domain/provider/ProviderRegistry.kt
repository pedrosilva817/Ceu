package pt.ceu.app.domain.provider

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.IPMA_MODEL_ID
import pt.ceu.app.domain.model.SourceAvailability
import pt.ceu.app.domain.model.WeatherModel

/** Single access point to the sources registered in Hilt (multibinding by [ForecastSource]). */
@Singleton
class ProviderRegistry @Inject constructor(
    private val providers: Map<ForecastSource, @JvmSuppressWildcards WeatherProvider>,
) {
    val sources: List<ForecastSource>
        get() = ForecastSource.entries.filter { it in providers }

    fun provider(source: ForecastSource): WeatherProvider =
        providers[source] ?: error("Source $source is not registered in ProviderModule")

    fun model(source: ForecastSource, modelId: String?): WeatherModel = provider(source).model(modelId)

    /** The app's single forecast. */
    val forecastModel: WeatherModel get() = provider(ForecastSource.OPEN_METEO).defaultModel

    /** The forecast to show: the blend, or with IPMA's forecast on top (Settings › IPMA forecast). */
    fun forecastModel(useIpma: Boolean): WeatherModel =
        if (useIpma) provider(ForecastSource.OPEN_METEO).model(IPMA_MODEL_ID) else forecastModel

    /** Sources with their models and whether they are ready to use. */
    fun availability(): Flow<List<SourceAvailability>> =
        combine(
            sources.map { source ->
                val p = provider(source)
                p.isConfigured.map { SourceAvailability(source, p.models, it) }
            },
        ) { it.toList() }
}
