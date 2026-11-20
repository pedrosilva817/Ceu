package pt.ceu.app.domain.model

import java.time.Instant

/** Uma imagem de radar de precipitação, servida em tiles XYZ. */
data class RadarFrame(
    val time: Instant,
    /** URL com {z}/{x}/{y}. */
    val tileUrlTemplate: String,
    /** true = previsão a curto prazo (nowcast), false = observação. */
    val isForecast: Boolean,
)
