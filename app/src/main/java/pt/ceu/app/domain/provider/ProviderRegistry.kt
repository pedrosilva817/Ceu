package pt.ceu.app.domain.provider

import pt.ceu.app.data.prefs.DisplayStore

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pt.ceu.app.domain.model.ForecastSource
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

    /** The forecast chosen in Settings (IPMA unless the user picked another model). */
    val forecastModel: WeatherModel get() = provider(ForecastSource.IPMA).model(DisplayStore.forecastModel.value)

    val forecastModelFlow: Flow<WeatherModel> get() = DisplayStore.forecastModel.map { provider(ForecastSource.IPMA).model(it) }

    val forecastModels: List<WeatherModel> get() = provider(ForecastSource.IPMA).models

    /** Sources with their models and whether they are ready to use. */
    fun availability(): Flow<List<SourceAvailability>> =
        combine(
            sources.map { source ->
                val p = provider(source)
                p.isConfigured.map { SourceAvailability(source, p.models, it) }
            },
        ) { it.toList() }
}
