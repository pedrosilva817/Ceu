package pt.ceu.app.domain.provider

import javax.inject.Inject
import javax.inject.Singleton
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel

/** Single access point to the sources registered in Hilt (multibinding by [ForecastSource]): only IPMA. */
@Singleton
class ProviderRegistry @Inject constructor(
    private val providers: Map<ForecastSource, @JvmSuppressWildcards WeatherProvider>,
) {
    fun provider(source: ForecastSource): WeatherProvider =
        providers[source] ?: error("Source $source is not registered in ProviderModule")

    /** The app's forecast: IPMA's. */
    val forecastModel: WeatherModel get() = provider(ForecastSource.IPMA).defaultModel
}
