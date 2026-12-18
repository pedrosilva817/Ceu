package pt.ceu.app.domain.model

import pt.ceu.app.domain.i18n.tr

/** Normalised conditions. [severity] is used to pick a day's representative condition. */
enum class WeatherCondition(
    private val labelPt: String,
    private val labelEn: String,
    val severity: Int,
    val isPrecipitation: Boolean,
) {
    CLEAR("Céu limpo", "Clear", 0, false),
    MOSTLY_CLEAR("Pouco nublado", "Mostly clear", 1, false),
    PARTLY_CLOUDY("Parcialmente nublado", "Partly cloudy", 2, false),
    CLOUDY("Nublado", "Cloudy", 3, false),
    FOG("Nevoeiro", "Fog", 4, false),
    DRIZZLE("Chuvisco", "Drizzle", 5, true),
    LIGHT_RAIN("Chuva fraca", "Light rain", 6, true),
    RAIN("Chuva", "Rain", 7, true),
    HEAVY_RAIN("Chuva forte", "Heavy rain", 8, true),
    SLEET("Chuva e neve", "Sleet", 9, true),
    SNOW("Neve", "Snow", 10, true),
    THUNDERSTORM("Trovoada", "Thunderstorm", 11, true);

    val label: String get() = tr(labelPt, labelEn)
}
