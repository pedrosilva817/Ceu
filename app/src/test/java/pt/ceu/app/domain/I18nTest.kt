package pt.ceu.app.domain

import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.i18n.AppLanguage
import pt.ceu.app.domain.i18n.I18n
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.util.Units
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter

class I18nTest {

    private val today = LocalDate.of(2026, 11, 20) // a Friday

    @After
    fun reset() {
        I18n.language = AppLanguage.DEFAULT
    }

    @Test
    fun `portuguese is the default`() {
        assertEquals(AppLanguage.PORTUGUESE, I18n.language)
        assertEquals("Céu limpo", WeatherCondition.CLEAR.label)
        assertEquals("Hoje, 20 de novembro", TimeFormat.dayTitle(today, today))
        assertEquals("1,5 mm", UnitFormatter().precipitation(1.5))
        assertEquals("SO", Units.compassPoint(225.0))
    }

    @Test
    fun `english switches labels, dates, numbers and errors`() {
        I18n.language = AppLanguage.ENGLISH
        assertEquals("Clear", WeatherCondition.CLEAR.label)
        assertEquals("Tomorrow, November 21", TimeFormat.dayTitle(today.plusDays(1), today))
        assertEquals("Sun", TimeFormat.shortDay(today.plusDays(2), today))
        assertEquals("1.5 mm", UnitFormatter().precipitation(1.5))
        assertEquals("SW", Units.compassPoint(225.0))
        assertEquals("An unexpected error occurred.", WeatherError.Unknown().message)
    }

    @Test
    fun `unknown saved tag falls back to portuguese`() {
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
    }
}
