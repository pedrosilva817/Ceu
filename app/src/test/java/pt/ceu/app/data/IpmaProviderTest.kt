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
    private val calledModels = mutableListOf<String>()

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
            calledModels += models
            // Moved 28 days later so its days line up with the IPMA sample (18 and 19 December).
            val text = TestResources.read("openmeteo_single.json")
                .replace("1795132800", "1797552000").replace("1795219200", "1797638400")
            return TestResources.json.decodeFromString(OpenMeteoResponse.serializer(), text)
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
        assertEquals(null, f.airQuality) // air quality failed, the forecast still came
    }

    @Test
    fun `IPMA days get rain amounts and gusts from a mean of models, the rest stays IPMA's`() = runTest {
        val f = provider.getForecast(41.36, -8.74, provider.defaultModel)
        assertEquals(IpmaProvider.BLEND_MODELS.toSet() + IpmaProvider.AROME_MODEL, calledModels.toSet())
        // Every fake model returns the same sample, 18 (3.2 mm, gusts 41) and 19 December (0 mm, gusts 28),
        // so the weighted mean equals it.
        val expected = mapOf(18 to (3.2 to 41.0), 19 to (0.0 to 28.0))
        f.daily.filter { it.date.monthValue == 12 && it.date.dayOfMonth in expected }.forEach { d ->
            val (mm, gust) = expected.getValue(d.date.dayOfMonth)
            assertEquals(mm, d.precipitationSumMm!!, 0.01)
            assertEquals(gust, d.windGustMaxKmh!!, 1.0)
        }
        assertEquals(null, f.daily.last().precipitationSumMm) // no Open-Meteo day to take it from
    }

    @Test
    fun `places IPMA does not cover use Open-Meteo`() = runTest {
        val f = provider.getForecast(42.88, -8.54, provider.defaultModel) // Santiago de Compostela
        assertEquals(ForecastSource.OPEN_METEO, f.source)
        assertEquals("best_match", openMeteoModels)
    }
}
