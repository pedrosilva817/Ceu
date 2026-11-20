package pt.ceu.app.domain.model

/** Condições normalizadas. [severity] serve para escolher a condição representativa de um dia. */
enum class WeatherCondition(val label: String, val severity: Int, val isPrecipitation: Boolean) {
    CLEAR("Céu limpo", 0, false),
    MOSTLY_CLEAR("Pouco nublado", 1, false),
    PARTLY_CLOUDY("Parcialmente nublado", 2, false),
    CLOUDY("Nublado", 3, false),
    FOG("Nevoeiro", 4, false),
    DRIZZLE("Chuvisco", 5, true),
    RAIN("Chuva", 6, true),
    HEAVY_RAIN("Chuva forte", 7, true),
    SLEET("Chuva e neve", 8, true),
    SNOW("Neve", 9, true),
    THUNDERSTORM("Trovoada", 10, true),
}
