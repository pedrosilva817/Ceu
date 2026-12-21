package pt.ceu.app.ui

import java.time.Instant
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.domain.util.Units
import pt.ceu.app.ui.common.TimeFormat

class FormatsTest {

    @After
    fun back24h() {
        TimeFormat.use24h = true
    }

    @Test
    fun `beaufort scale`() {
        assertEquals(0, Units.kmhToBeaufort(0.5))
        assertEquals(3, Units.kmhToBeaufort(15.0))
        assertEquals(6, Units.kmhToBeaufort(45.0))
        assertEquals(12, Units.kmhToBeaufort(130.0))
    }

    @Test
    fun `12-hour times`() {
        val zone = ZoneId.of("Europe/Lisbon")
        val t = Instant.parse("2026-12-18T13:00:00Z")
        assertEquals("13:00", TimeFormat.hourLabel(t, zone))
        TimeFormat.use24h = false
        assertEquals("1 PM", TimeFormat.hourLabel(t, zone))
        assertEquals("1:00 PM", TimeFormat.time(t, zone))
    }
}
