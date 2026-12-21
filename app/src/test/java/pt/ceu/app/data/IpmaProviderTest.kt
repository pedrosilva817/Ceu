package pt.ceu.app.data

import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.TestResources
import pt.ceu.app.data.remote.ipma.IpmaApi
import pt.ceu.app.data.remote.ipma.IpmaEntry
import pt.ceu.app.data.remote.ipma.IpmaLocation
import pt.ceu.app.data.remote.ipma.IpmaMapper
import pt.ceu.app.data.remote.ipma.IpmaProvider
import pt.ceu.app.data.remote.ipma.IpmaWarning
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WarningLevel

class IpmaProviderTest {

    private var fakeWarnings: () -> List<IpmaWarning> = { emptyList() }

    private val ipmaApi = object : IpmaApi {
        override suspend fun locations() = listOf(
            IpmaLocation(1131300, "Póvoa de Varzim", "41.3800", "-8.7600", warningArea = "PTO", districtId = 13),
            IpmaLocation(1030300, "Póvoa de Lanhoso", "41.5800", "-8.2700", warningArea = "BRG", districtId = 3),
            IpmaLocation(1010100, "Águeda", "40.5800", "-8.4400", warningArea = "AVR", districtId = 1),
            IpmaLocation(4220500, "Ponta Delgada", "37.7400", "-25.6700", regionId = 3, districtId = 42),
        )
        override suspend fun aggregate(locationId: Int) =
            TestResources.json.decodeFromString(ListSerializer(IpmaEntry.serializer()), TestResources.read("ipma_aggregate.json"))
        override suspend fun warnings(): List<IpmaWarning> = fakeWarnings()
    }

    private val provider = IpmaProvider(ipmaApi, IpmaMapper())

    @Test
    fun `places in Portugal use IPMA`() = runTest {
        val f = provider.getForecast(41.36, -8.74, provider.defaultModel) // Vila do Conde, 2.5 km away
        assertEquals(ForecastSource.IPMA, f.source)
        assertEquals(1, provider.models.size)
    }

    @Test(expected = WeatherError.OutsideCoverage::class)
    fun `places IPMA does not cover give a clear error`() = runTest {
        provider.getForecast(42.88, -8.54, provider.defaultModel) // Santiago de Compostela
    }

    @Test
    fun `warnings for the place's district come with the forecast, and a failure does not stop it`() = runTest {
        fakeWarnings = {
            listOf(
                IpmaWarning("PTO", "Precipitação", "yellow", "2099-12-20T06:00:00", "2099-12-21T06:00:00"),
                IpmaWarning("PTO", "Vento", "orange", "2099-12-20T06:00:00", "2099-12-21T06:00:00"),
                IpmaWarning("PTO", "Nevoeiro", "green", "2099-12-20T06:00:00", "2099-12-21T06:00:00"),
                IpmaWarning("LSB", "Precipitação", "red", "2099-12-20T06:00:00", "2099-12-21T06:00:00"),
            )
        }
        val f = provider.getForecast(41.38, -8.76, provider.defaultModel)
        assertEquals(listOf(WarningLevel.ORANGE, WarningLevel.YELLOW), f.warnings.map { it.level })
        assertEquals("Vento", f.warnings.first().type)

        fakeWarnings = { error("offline") }
        assertTrue(provider.getForecast(41.38, -8.76, provider.defaultModel).warnings.isEmpty())
    }

    @Test
    fun `warnings that ended are left out`() {
        val now = Instant.parse("2026-12-21T12:00:00Z")
        val list = IpmaMapper().warnings(
            listOf(IpmaWarning("PTO", "Vento", "yellow", "2026-12-20T06:00:00", "2026-12-21T06:00:00")),
            "PTO", ZoneId.of("Europe/Lisbon"), now,
        )
        assertTrue(list.isEmpty())
    }

    @Test
    fun `places are searched in IPMA's own list, without minding accents`() = runTest {
        assertEquals(listOf("Póvoa de Lanhoso", "Póvoa de Varzim"), provider.searchPlaces("povoa").map { it.name })
        assertEquals("Porto", provider.searchPlaces("varzim").single().region)
        assertEquals("Águeda", provider.searchPlaces("AGUEDA").single().name)
        assertEquals(ZoneId.of("Atlantic/Azores"), provider.searchPlaces("delgada").single().timeZone)
        assertTrue(provider.searchPlaces("Santiago de Compostela").isEmpty())
    }
}
