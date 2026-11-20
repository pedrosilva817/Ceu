package pt.ceu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.ceu.app.domain.util.Agreement
import pt.ceu.app.domain.util.ModelComparison

class ModelComparisonTest {

    @Test
    fun `calcula divergência por ponto e média`() {
        val stats = ModelComparison.analyze(
            series = listOf(
                listOf(10.0, 11.0, 12.0),
                listOf(11.0, 13.0, null),
                listOf(10.0, null, null),
            ),
            someThreshold = 1.5,
            largeThreshold = 3.5,
        )
        assertEquals(listOf(1.0, 2.0, null), stats.spreads)
        assertEquals(1, stats.maxSpreadIndex)
        assertEquals(2.0, stats.maxSpread, 1e-9)
        assertEquals(1.5, stats.meanSpread, 1e-9)
        assertEquals(Agreement.SOME, stats.agreement)
    }

    @Test
    fun `modelos próximos concordam e afastados divergem`() {
        val close = ModelComparison.analyze(listOf(listOf(20.0, 21.0), listOf(20.5, 21.4)), 1.5, 3.5)
        assertEquals(Agreement.AGREE, close.agreement)

        val far = ModelComparison.analyze(listOf(listOf(20.0, 21.0), listOf(25.0, 26.0)), 1.5, 3.5)
        assertEquals(Agreement.LARGE, far.agreement)
    }

    @Test
    fun `um só modelo não tem divergência`() {
        val stats = ModelComparison.analyze(listOf(listOf(1.0, 2.0)), 1.5, 3.5)
        assertNull(stats.maxSpreadIndex)
        assertEquals(Agreement.AGREE, stats.agreement)
    }
}
