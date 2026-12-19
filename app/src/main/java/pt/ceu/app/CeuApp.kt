package pt.ceu.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import pt.ceu.app.data.prefs.LanguageStore
import pt.ceu.app.data.prefs.PerformanceStore
import pt.ceu.app.data.prefs.DisplayStore
import pt.ceu.app.data.sync.ForecastSyncWorker
import pt.ceu.app.domain.i18n.I18n

@HiltAndroidApp
class CeuApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        I18n.language = LanguageStore.read(this)
        PerformanceStore.init(this)
        DisplayStore.init(this)
        // Earlier versions stored a Windy API key here; the source is gone, so the key is wiped.
        deleteSharedPreferences("secure_keys")
        ForecastSyncWorker.schedule(this)
    }
}
