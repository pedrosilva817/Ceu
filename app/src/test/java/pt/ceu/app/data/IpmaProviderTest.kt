package pt.ceu.app.data

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.ipma.IpmaApi
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaLocation
import pt.ceu.app.data.remote.ipma.IpmaMapper
import pt.ceu.app.data.remote.ipma.IpmaProvider
import pt.ceu.app.data.remote.openmeteo.AirQualityApi
import pt.ceu.app.data.remote.openmeteo.AirQualityResponse
import pt.ceu.app.data.remote.openmeteo.OpenMeteoApi
import pt.ceu.app.data.remote.openmeteo.OpenMeteoMapper
import pt.ceu.app.data.remote.openmeteo.OpenMeteoResponse
import pt.ceu.app.domain.model.ForecastSource

class IpmaProviderTest {

    private var openMeteoModels: String? = null

    private val ipmaApi = object : IpmaApi {
        override suspend fun locations() = listOf(IpmaLocation(1131300, "Póvoa de Varzim", "41.3800", "-8.7600"))
        override suspend fun aggregate(locationId: Int) =
            TestResources.json.decodeFromString(ListSerializer(IpmaEntry.serializer()), TestResources.read("ipma_aggregate.json"))
    }

    private val openMeteoApi = object : OpenMeteoApi {
        override suspend fun forecast(
            latitude: Double, longitude: Double, models: String, current: String, hourly: String, daily: String,
            timezone: String, forecastDays: Int, timeFormat: String, windSpeedUnit: String,
            precipitationUnit: String, temperatureUnit: String,
        ): OpenMeteoResponse {
            openMeteoModels = models
            return TestResources.json.decodeFromString(OpenMeteoResponse.serializer(), TestResources.read("openmeteo_single.json"))
        }

        override suspend fun currentByModel(latitude: Double, longitude: Double, models: String, current: String, timezone: String) =
            kotlinx.serialization.json.JsonObject(emptyMap())
    }

    private val airApi = object : AirQualityApi {
        override suspend fun airQuality(
            latitude: Double, longitude: Double, current: String, hourly: String, forecastDays: Int, timeFormat: String,
        ): AirQualityResponse = error("offline")
    }

    private val provider = IpmaProvider(ipmaApi, IpmaMapper(), openMeteoApi, OpenMeteoMapper(), airApi)

    @Test
    fun `another forecast chosen in Settings comes from Open-Meteo with that model`() = runTest {
        val f = provider.getForecast(41.38, -8.76, provider.model("ecmwf_ifs025"))
        assertEquals("ecmwf_ifs025", openMeteoModels)
        assertEquals(pt.ceu.app.domain.model.ForecastSource.OPEN_METEO, f.source)
    }

    @Test
    fun `places in Portugal use IPMA`() = runTest {
        val f = provider.getForecast(41.36, -8.74, provider.defaultModel) // Vila do Conde, 2.5 km away
        assertEquals(ForecastSource.IPMA, f.source)
        assertEquals(null, openMeteoModels)
        assertEquals(null, f.airQuality) // air quality failed, the forecast still came
    }

    @Test
    fun `places IPMA does not cover use Open-Meteo`() = runTest {
        val f = provider.getForecast(42.88, -8.54, provider.defaultModel) // Santiago de Compostela
        assertEquals(ForecastSource.OPEN_METEO, f.source)
        assertEquals("best_match", openMeteoModels)
    }
}
