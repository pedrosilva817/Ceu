package pt.ceu.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import pt.ceu.app.data.notifications.RainAlertNotifier
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.repository.WidgetUpdater
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.util.suspendRunCatching

/**
 * Atualiza em segundo plano a previsão de todas as localizações com a fonte/modelo por defeito.
 * Depois atualiza o widget e, se ativado, avisa de chuva na primeira localização.
 */
@HiltWorker
class ForecastSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val locations: LocationRepository,
    private val forecasts: ForecastRepository,
    private val settings: SettingsRepository,
    private val registry: ProviderRegistry,
    private val widget: WidgetUpdater,
    private val rainAlerts: RainAlertNotifier,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = settings.preferences.first()
        val model = registry.model(prefs.defaultSource, prefs.defaultModelId)
        val saved = locations.locations.first()
        if (saved.isEmpty()) return Result.success()

        val results = saved.map { location -> suspendRunCatching { forecasts.refresh(location, model) } }
        forecasts.pruneCache(Duration.ofDays(7))
        widget.update()

        // A primeira localização é a do dispositivo (se existir) ou o primeiro favorito.
        val primaryForecast = results.firstOrNull()?.getOrNull()
        if (prefs.rainAlertsEnabled && primaryForecast != null) {
            rainAlerts.notifyIfNeeded(saved.first(), primaryForecast)
        }

        val failures = results.mapNotNull { it.exceptionOrNull() }
        return when {
            failures.isEmpty() -> Result.success()
            failures.size == results.size && failures.all { (it as? WeatherError)?.isRetryable == true } ->
                Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "forecast-sync"

        /** A cada 2 h (o sistema pode adiar), só com rede. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ForecastSyncWorker>(2, TimeUnit.HOURS, 30, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
