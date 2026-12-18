package pt.ceu.app.data.repository

import android.util.Log
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pt.ceu.app.data.local.CachedForecastEntity
import pt.ceu.app.data.local.ForecastDao
import pt.ceu.app.data.remote.retryWithBackoff
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.ModelForecastResult

@Singleton
class ForecastRepositoryImpl @Inject constructor(
    private val registry: ProviderRegistry,
    private val dao: ForecastDao,
    private val json: Json,
) : ForecastRepository {

    override fun observeCached(location: SavedLocation, model: WeatherModel): Flow<Forecast?> =
        dao.observe(location.cacheKey, model.source.name, model.id)
            .distinctUntilChanged()
            .map { it?.let(::decode) }

    override suspend fun refresh(location: SavedLocation, model: WeatherModel): Forecast {
        val provider = registry.provider(model.source)
        val forecast = retryWithBackoff {
            provider.getForecast(location.latitude, location.longitude, model, location.timeZone)
        }
        dao.upsert(
            CachedForecastEntity(
                locationKey = location.cacheKey,
                source = model.source.name,
                modelId = model.id,
                payload = json.encodeToString(Forecast.serializer(), forecast),
                fetchedAt = forecast.fetchedAt.toEpochMilli(),
            ),
        )
        return forecast
    }

    override suspend fun compare(location: SavedLocation, models: List<WeatherModel>): List<ModelForecastResult> {
        val results = models.groupBy { it.source }.flatMap { (source, sourceModels) ->
            registry.provider(source)
                .getForecasts(location.latitude, location.longitude, sourceModels, location.timeZone)
                .entries
        }.associate { it.key to it.value }

        return models.map { model ->
            val result = results[model]
            ModelForecastResult(
                model = model,
                forecast = result?.getOrNull(),
                error = result?.exceptionOrNull()?.let { it as? WeatherError ?: WeatherError.Unknown(it) },
            )
        }
    }

    override suspend fun pruneCache(olderThan: Duration) {
        dao.deleteOlderThan(Instant.now().minus(olderThan).toEpochMilli())
    }

    /** An unreadable cache entry (e.g. after the domain model changes) is treated as missing. */
    private fun decode(entity: CachedForecastEntity): Forecast? =
        runCatching { json.decodeFromString(Forecast.serializer(), entity.payload) }
            .onFailure { Log.w("ForecastRepository", "Invalid cache entry for ${entity.locationKey}", it) }
            .getOrNull()
}
