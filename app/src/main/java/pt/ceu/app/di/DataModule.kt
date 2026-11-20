package pt.ceu.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.MapKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import javax.inject.Singleton
import pt.ceu.app.data.local.CeuDatabase
import pt.ceu.app.data.local.ForecastDao
import pt.ceu.app.data.local.LocationDao
import pt.ceu.app.data.prefs.SettingsRepositoryImpl
import pt.ceu.app.data.remote.openmeteo.OpenMeteoProvider
import pt.ceu.app.data.remote.radar.RadarRepositoryImpl
import pt.ceu.app.domain.repository.RadarRepository
import pt.ceu.app.domain.repository.WidgetUpdater
import pt.ceu.app.widget.GlanceWidgetUpdater
import pt.ceu.app.data.remote.windy.WindyProvider
import pt.ceu.app.data.repository.ForecastRepositoryImpl
import pt.ceu.app.data.repository.LocationRepositoryImpl
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.provider.WeatherProvider
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.SettingsRepository

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CeuDatabase =
        Room.databaseBuilder(context, CeuDatabase::class.java, "ceu.db").build()

    @Provides
    fun provideLocationDao(db: CeuDatabase): LocationDao = db.locationDao()

    @Provides
    fun provideForecastDao(db: CeuDatabase): ForecastDao = db.forecastDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}

@MapKey
annotation class SourceKey(val value: ForecastSource)

/** Registo das fontes. Uma nova fonte = um novo @Binds aqui. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ProviderModule {

    @Binds
    @IntoMap
    @SourceKey(ForecastSource.OPEN_METEO)
    abstract fun bindOpenMeteo(provider: OpenMeteoProvider): WeatherProvider

    @Binds
    @IntoMap
    @SourceKey(ForecastSource.WINDY)
    abstract fun bindWindy(provider: WindyProvider): WeatherProvider
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindForecastRepository(impl: ForecastRepositoryImpl): ForecastRepository

    @Binds
    abstract fun bindLocationRepository(impl: LocationRepositoryImpl): LocationRepository

    @Binds
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    abstract fun bindRadarRepository(impl: RadarRepositoryImpl): RadarRepository

    @Binds
    abstract fun bindWidgetUpdater(impl: GlanceWidgetUpdater): WidgetUpdater
}
