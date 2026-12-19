package pt.ceu.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingWorkPolicy
import pt.ceu.app.data.prefs.DisplayStore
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
 * Refreshes the forecast of every location in the background with the default source/model.
 * Then updates the widget and, if enabled, sends a rain alert for the first location.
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
        val model = registry.forecastModel
        val saved = locations.locations.first()
        if (saved.isEmpty()) return Result.success()

        val results = saved.map { location -> suspendRunCatching { forecasts.refresh(location, model) } }
        forecasts.pruneCache(Duration.ofDays(7))
        widget.update()

        // The first location is the device's (if any) or the first saved place.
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
        private const val NOW_NAME = "forecast-sync-now"

        /** A one-off refresh of every location, now (from Settings > Troubleshooting). */
        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<ForecastSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        /** At the interval chosen in Settings (the system may defer it), only with network. */
        fun schedule(context: Context) {
            val minutes = DisplayStore.refreshMinutes.toLong().coerceAtLeast(15)
            val request = PeriodicWorkRequestBuilder<ForecastSyncWorker>(minutes, TimeUnit.MINUTES, (minutes / 4).coerceAtLeast(5), TimeUnit.MINUTES)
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
