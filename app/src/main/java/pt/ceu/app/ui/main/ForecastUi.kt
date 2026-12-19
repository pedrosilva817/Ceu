package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.AqiScale
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.common.SkyUi

/** Everything one main screen page shows, already formatted. */
data class ForecastUi(
    val header: HeaderUi,
    val sky: SkyUi,
    val hourlySummary: String,
    val hourly: List<HourlyItemUi>,
    val daily: List<DailyRowUi>,
    val details: DetailsUi,
    val updatedLabel: String,
    val sourceLabel: String,
    /** Local time at the location, "14:32". */
    val localTime: String,
    val rainChart: RainChartUi? = null,
    val sunMoon: SunMoonUi? = null,
    val airQuality: AirQualityUi? = null,
    val pollen: PollenUi? = null,
)

/** Chance of precipitation over the next 24 hours. */
data class RainChartUi(
    /** 0..1 per hour. */
    val values: List<Float>,
    /** Hour labels with their index in [values]: (0, "Agora"), (6, "16:00")… */
    val labels: List<Pair<Int, String>>,
    val contentDescription: String,
)

data class SunMoonUi(
    val sunrise: String,
    val sunset: String,
    /** Sun's position between sunrise (0) and sunset (1); null at night. */
    val sunProgress: Float?,
    /** "9 h 11 min de luz do dia" */
    val dayLength: String,
    val moonName: String,
    /** 0 new … 0.5 full … 1 new, for drawing the moon. */
    val moonCycle: Float,
    /** "64 %" */
    val moonIllumination: String,
    /** "23/12" */
    val nextFullMoon: String,
    val nextNewMoon: String,
)

data class AirQualityUi(
    val aqi: Int,
    /** "Razoável" */
    val level: String,
    val advice: String,
    /** Position on the 0–100 scale (0..1). */
    val fraction: Float,
    /** Next hours' index, for the bars. */
    val bars: List<Int>,
    val barLabels: List<Pair<Int, String>>,
    /** "PM2,5: 5 µg/m³ · PM10: 13 µg/m³" */
    val detail: String?,
    val scale: AqiScale = AqiScale.EU,
)

data class PollenUi(val items: List<PollenItemUi>)

data class PollenItemUi(
    /** "Árvores" */
    val name: String,
    /** "Nenhum", "Baixo", … */
    val level: String,
    /** 0 none … 4 very high. */
    val index: Int,
)

data class HeaderUi(
    val locationName: String,
    val isDeviceLocation: Boolean,
    /** "18°" */
    val temperature: String,
    val condition: String,
    /** "Máx.: 21° Mín.: 12°" */
    val highLow: String,
    /** Collapsed header line: "18° | Céu limpo" */
    val compactLine: String,
    /** Small note under the highs and lows: "Previsão: IPMA". */
    val sourceNote: String = "",
    /** "16°/12°" next to the big temperature. */
    val highLowShort: String = "",
    /** "SÁBADO, 19 DE DEZEMBRO" */
    val dateLabel: String = "",
)

sealed interface HourlyItemUi {
    val contentDescription: String

    data class Hour(
        /** "Agora" (now) or "14" */
        val label: String,
        val condition: WeatherCondition,
        val isDay: Boolean,
        val temperature: String,
        /** "40%" (whenever the source gives a chance), otherwise null. */
        val precipitationChance: String?,
        override val contentDescription: String,
        /** Where the wind comes from, for the arrow. */
        val windDirectionDeg: Float? = null,
        /** "15" (in the chosen unit). */
        val windSpeed: String? = null,
    ) : HourlyItemUi

    data class SunEvent(
        /** "07:35" */
        val time: String,
        val isSunrise: Boolean,
        /** "Nascer do sol" (sunrise) / "Pôr do sol" (sunset) */
        val label: String,
        override val contentDescription: String,
    ) : HourlyItemUi
}

data class DailyRowUi(
    /** "Hoje" (today), "Seg", ... */
    val dayLabel: String,
    val condition: WeatherCondition,
    val precipitationChance: String?,
    val min: String,
    val max: String,
    /** Values in °C, for the bar's colour gradient. */
    val minC: Double,
    val maxC: Double,
    /** Position of the day's range within the week's range (0..1). */
    val rangeStart: Float,
    val rangeEnd: Float,
    /** Today only: position of the current temperature (0..1). */
    val currentMarker: Float?,
    val contentDescription: String,
    /** Detail shown when the day is tapped. */
    val detail: DayDetailUi,
    /** Strongest wind of the day, "19" (in the chosen unit). */
    val windSpeed: String? = null,
    /** Where that wind comes from, for the arrow. */
    val windDirectionDeg: Float? = null,
    /** Column header: "Hoje", "Dom", and the date, "20 dez". */
    val shortDay: String = dayLabel,
    val dateLabel: String = "",
    val isToday: Boolean = false,
    /** Expected precipitation, when the source gives amounts: bar height (mm) and label ("7,3"). */
    val precipitationMm: Double? = null,
    val precipitationAmount: String? = null,
    /** IPMA's 1–3 intensity, used for the bar when there are no amounts. */
    val precipitationIntensity: Int? = null,
    val chancePercent: Int? = null,
    /** Strongest gust (or, without gusts, strongest wind) as a number in the chosen unit. */
    val wind: String? = null,
    val windIsGust: Boolean = false,
    val windStrong: Boolean = false,
    val precipitationUnit: String = "mm",
    val windUnit: String = "km/h",
    /** Where amounts and gusts come from when it is not the forecast's own source (IPMA → "Open-Meteo"). */
    val amountSource: String? = null,
)

/** Sheet with the hour-by-hour forecast of one day. */
data class DayDetailUi(
    /** "Sábado, 22 de novembro" */
    val title: String,
    /** "Chuva · Máx.: 17° Mín.: 12°" */
    val summary: String,
    /** Label/value pairs: precipitation, wind, sun, UV, model agreement. */
    val facts: List<Pair<String, String>>,
    /** Hours of that day (empty if the source has no hourly data that far ahead). */
    val hours: List<HourlyItemUi>,
)

/** Grid cards. Null = the source does not provide it; the card is hidden. */
data class DetailsUi(
    val uv: UvUi?,
    val sun: SunUi?,
    val wind: WindUi?,
    val precipitation: PrecipitationUi?,
    val feelsLike: FeelsLikeUi?,
    val humidity: HumidityUi?,
    val visibility: VisibilityUi?,
    val pressure: PressureUi?,
)

data class UvUi(val value: Int, val level: String, val fraction: Float, val advice: String)

data class SunUi(
    /** "PÔR DO SOL" or "NASCER DO SOL" (the next event). */
    val title: String,
    val nextTime: String,
    /** "Nascer do sol: 07:36" (sunrise) */
    val secondary: String,
    /** Positions across the local day (0..1) to draw the curve. */
    val sunriseOfDay: Float,
    val sunsetOfDay: Float,
    val nowOfDay: Float,
)

data class WindUi(
    val speed: String,
    val unit: String,
    val gust: String?,
    val directionDeg: Float?,
    /** "NO" */
    val compass: String?,
)

data class PrecipitationUi(
    /** "3,2 mm" */
    val amount: String,
    /** "Hoje" (today) */
    val period: String,
    val detail: String,
)

data class FeelsLikeUi(val value: String, val detail: String)

data class HumidityUi(val value: String, val detail: String?)

data class VisibilityUi(val value: String, val detail: String)

enum class PressureTrend(private val labelPt: String, private val labelEn: String) {
    RISING("A subir", "rising"),
    FALLING("A descer", "falling"),
    STEADY("Estável", "steady");

    val label: String get() = tr(labelPt, labelEn)
}

data class PressureUi(
    val value: String,
    val unit: String,
    /** Position on the arc between 960 and 1060 hPa (0..1). */
    val fraction: Float,
    val trend: PressureTrend,
)
