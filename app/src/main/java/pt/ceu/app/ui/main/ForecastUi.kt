package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.common.SkyUi

/** Tudo o que uma página do ecrã principal mostra, já formatado. */
data class ForecastUi(
    val header: HeaderUi,
    val sky: SkyUi,
    val hourlySummary: String,
    val hourly: List<HourlyItemUi>,
    val daily: List<DailyRowUi>,
    val details: DetailsUi,
    val updatedLabel: String,
    val sourceLabel: String,
    /** Hora local da localização, "14:32". */
    val localTime: String,
)

data class HeaderUi(
    val locationName: String,
    val isDeviceLocation: Boolean,
    /** "18°" */
    val temperature: String,
    val condition: String,
    /** "Máx.: 21° Mín.: 12°" */
    val highLow: String,
    /** Linha do cabeçalho comprimido: "18° | Céu limpo" */
    val compactLine: String,
)

sealed interface HourlyItemUi {
    val contentDescription: String

    data class Hour(
        /** "Agora" ou "14" */
        val label: String,
        val condition: WeatherCondition,
        val isDay: Boolean,
        val temperature: String,
        /** "40%" quando relevante, senão null. */
        val precipitationChance: String?,
        override val contentDescription: String,
    ) : HourlyItemUi

    data class SunEvent(
        /** "07:35" */
        val time: String,
        val isSunrise: Boolean,
        /** "Nascer do sol" / "Pôr do sol" */
        val label: String,
        override val contentDescription: String,
    ) : HourlyItemUi
}

data class DailyRowUi(
    /** "Hoje", "Seg", ... */
    val dayLabel: String,
    val condition: WeatherCondition,
    val precipitationChance: String?,
    val min: String,
    val max: String,
    /** Valores em °C, para o gradiente de cor da barra. */
    val minC: Double,
    val maxC: Double,
    /** Posição do intervalo do dia dentro do intervalo da semana (0..1). */
    val rangeStart: Float,
    val rangeEnd: Float,
    /** Só no dia de hoje: posição da temperatura atual (0..1). */
    val currentMarker: Float?,
    val contentDescription: String,
    /** Detalhe ao tocar no dia. */
    val detail: DayDetailUi,
)

/** Folha com a previsão hora a hora de um dia. */
data class DayDetailUi(
    /** "Sábado, 22 de novembro" */
    val title: String,
    /** "Chuva · Máx.: 17° Mín.: 12°" */
    val summary: String,
    /** Pares rótulo/valor: precipitação, vento, sol, UV. */
    val facts: List<Pair<String, String>>,
    /** Horas desse dia (vazio se a fonte não tiver dados horários tão longe). */
    val hours: List<HourlyItemUi>,
)

/** Cartões da grelha. Null = a fonte não fornece; o cartão é omitido. */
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
    /** "PÔR DO SOL" ou "NASCER DO SOL" (o próximo evento). */
    val title: String,
    val nextTime: String,
    /** "Nascer do sol: 07:36" */
    val secondary: String,
    /** Posições ao longo do dia local (0..1) para desenhar a curva. */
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
    /** "Hoje" */
    val period: String,
    val detail: String,
)

data class FeelsLikeUi(val value: String, val detail: String)

data class HumidityUi(val value: String, val detail: String?)

data class VisibilityUi(val value: String, val detail: String)

enum class PressureTrend(val label: String) { RISING("A subir"), FALLING("A descer"), STEADY("Estável") }

data class PressureUi(
    val value: String,
    val unit: String,
    /** Posição no arco entre 960 e 1060 hPa (0..1). */
    val fraction: Float,
    val trend: PressureTrend,
)
