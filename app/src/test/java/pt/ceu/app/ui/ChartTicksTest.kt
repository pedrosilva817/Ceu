package pt.ceu.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.ui.compare.niceTicks

class ChartTicksTest {

    @Test
    fun `marcas redondas que cobrem o intervalo`() {
        assertEquals(listOf(5.0, 10.0, 15.0, 20.0, 25.0), niceTicks(9.3, 21.7, fromZero = false))
    }

    @Test
    fun `barras começam em zero`() {
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0, 4.0), niceTicks(0.4, 3.2, fromZero = true))
    }

    @Test
    fun `intervalo nulo não rebenta`() {
        val ticks = niceTicks(12.0, 12.0, fromZero = false)
        assertEquals(12.0, ticks.first(), 1e-9)
        assertEquals(true, ticks.last() > ticks.first())
    }
}
