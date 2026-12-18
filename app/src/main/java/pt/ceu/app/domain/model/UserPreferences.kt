package pt.ceu.app.domain.model

enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

enum class WindSpeedUnit { KMH, MS, KNOTS }

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windSpeedUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    val theme: ThemePreference = ThemePreference.DARK,
    val rainAlertsEnabled: Boolean = false,
    /** Use IPMA's official forecast wherever it covers the place (Portugal). */
    val useIpma: Boolean = false,
)
