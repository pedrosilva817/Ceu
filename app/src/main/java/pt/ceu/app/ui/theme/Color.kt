package pt.ceu.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Background gradients by condition/time of day (top to bottom). Original palette. */
object SkyColors {
    val ClearDay = listOf(Color(0xFF2E6FC8), Color(0xFF5A9BE0), Color(0xFF8CC2F0))
    val ClearNight = listOf(Color(0xFF0A1027), Color(0xFF16224A), Color(0xFF283A6B))
    val CloudyDay = listOf(Color(0xFF55687F), Color(0xFF7A8DA3), Color(0xFF9EAEC0))
    val CloudyNight = listOf(Color(0xFF1B222E), Color(0xFF2C3544), Color(0xFF3E4859))
    val Rain = listOf(Color(0xFF2F3D4F), Color(0xFF435468), Color(0xFF5B6D82))
    val Thunder = listOf(Color(0xFF1A1830), Color(0xFF2E2A4A), Color(0xFF494366))
    val Snow = listOf(Color(0xFF6E86A3), Color(0xFF9BB0C8), Color(0xFFC9D6E4))
    val Fog = listOf(Color(0xFF6F7780), Color(0xFF8C939B), Color(0xFFAAB0B6))
    val Sunset = listOf(Color(0xFF3B4E8C), Color(0xFFB0698A), Color(0xFFF0A27A))
}

/** "Frosted glass" cards. */
object GlassColors {
    val Fill = Color.White.copy(alpha = 0.14f)
    val FillDim = Color(0xFF0D121C).copy(alpha = 0.62f)
    val Border = Color.White.copy(alpha = 0.18f)
    val Divider = Color.White.copy(alpha = 0.22f)
}

object TextColors {
    val Primary = Color.White
    val Secondary = Color.White.copy(alpha = 0.72f)
    val Tertiary = Color.White.copy(alpha = 0.55f)
}

/** Temperature scale for the 10-day forecast bars (°C → colour). */
val TemperatureStops = listOf(
    -10f to Color(0xFF7B6CF6),
    0f to Color(0xFF4AA3F0),
    10f to Color(0xFF5FD3C6),
    18f to Color(0xFFB6E36A),
    24f to Color(0xFFF6D35B),
    30f to Color(0xFFF59A45),
    38f to Color(0xFFE5533D),
)

val PrecipitationBlue = Color(0xFF7FC8FF)
