package pt.ceu.app.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import pt.ceu.app.BuildConfig
import pt.ceu.app.data.remote.openmeteo.GeocodingApi
import pt.ceu.app.data.remote.openmeteo.OpenMeteoApi
import pt.ceu.app.data.remote.ipma.IpmaApi
import pt.ceu.app.data.update.GitHubApi
import pt.ceu.app.data.remote.windy.WindyApi
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true // Windy needs "levels" even with the default value
        explicitNulls = false
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                // BASIC does not log bodies: the Windy key (in the POST body) never reaches the log.
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideOpenMeteoApi(client: OkHttpClient, json: Json): OpenMeteoApi =
        retrofit("https://api.open-meteo.com/", client, json).create(OpenMeteoApi::class.java)

    @Provides
    @Singleton
    fun provideGeocodingApi(client: OkHttpClient, json: Json): GeocodingApi =
        retrofit("https://geocoding-api.open-meteo.com/", client, json).create(GeocodingApi::class.java)

    @Provides
    @Singleton
    fun provideWindyApi(client: OkHttpClient, json: Json): WindyApi =
        retrofit("https://api.windy.com/", client, json).create(WindyApi::class.java)

    @Provides
    @Singleton
    fun provideIpmaApi(client: OkHttpClient, json: Json): IpmaApi =
        retrofit("https://api.ipma.pt/", client, json).create(IpmaApi::class.java)

    @Provides
    @Singleton
    fun provideGitHubApi(client: OkHttpClient, json: Json): GitHubApi =
        retrofit("https://api.github.com/", client, json).create(GitHubApi::class.java)

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
}
