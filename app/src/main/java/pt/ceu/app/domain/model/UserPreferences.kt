package pt.ceu.app.domain.model

/** The app is metric, in 24-hour time and dark: only the rain alerts are a choice. */
data class UserPreferences(
    val rainAlertsEnabled: Boolean = false,
)
