package pt.ceu.app.domain.provider

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.SourceAvailability
import pt.ceu.app.domain.model.WeatherModel

/** Ponto único de acesso às fontes registadas no Hilt (multibinding por [ForecastSource]). */
@Singleton
class ProviderRegistry @Inject constructor(
    private val providers: Map<ForecastSource, @JvmSuppressWildcards WeatherProvider>,
) {
    val sources: List<ForecastSource>
        get() = ForecastSource.entries.filter { it in providers }

    fun provider(source: ForecastSource): WeatherProvider =
        providers[source] ?: error("Fonte $source não registada em ProviderModule")

    fun model(source: ForecastSource, modelId: String?): WeatherModel = provider(source).model(modelId)

    /** Fontes com os respetivos modelos e se estão prontas a usar. */
    fun availability(): Flow<List<SourceAvailability>> =
        combine(
            sources.map { source ->
                val p = provider(source)
                p.isConfigured.map { SourceAvailability(source, p.models, it) }
            },
        ) { it.toList() }
}
