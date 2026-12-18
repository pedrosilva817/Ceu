package pt.ceu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ceu.app.domain.util.AppVersion

class AppVersionTest {

    @Test
    fun `parses tags with prefix, missing parts and suffixes`() {
        assertEquals(listOf(0, 2, 0), AppVersion.parse("v0.2.0"))
        assertEquals(listOf(1, 2, 0), AppVersion.parse("1.2"))
        assertEquals(listOf(1, 2, 3), AppVersion.parse("1.2.3-beta"))
    }

    @Test
    fun `compares numerically, not as text`() {
        assertTrue(AppVersion.isNewer("0.10.0", "0.9.9"))
        assertTrue(AppVersion.isNewer("v1.0.0", "0.9.0"))
        assertFalse(AppVersion.isNewer("0.2.0", "0.2.0"))
        assertFalse(AppVersion.isNewer("0.1.9", "0.2.0"))
    }

    @Test
    fun `version code grows with the version`() {
        assertEquals(200, AppVersion.code("0.2.0"))
        assertEquals(10203, AppVersion.code("1.2.3"))
        assertTrue(AppVersion.code("0.10.0") > AppVersion.code("0.9.9"))
    }
}
