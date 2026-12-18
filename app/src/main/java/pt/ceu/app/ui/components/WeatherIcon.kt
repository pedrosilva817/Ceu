package pt.ceu.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import pt.ceu.app.domain.model.WeatherCondition

/**
 * Hand-drawn condition icons (rounded, colourful, original design).
 * All coordinates are fractions of the icon's side.
 */
@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(modifier.size(size).then(semantics)) { drawWeatherIcon(condition, isDay) }
}

private object IconColors {
    val Sun = Color(0xFFFFC93C)
    val Moon = Color(0xFFE9E7F2)
    val Cloud = Color(0xFFF4F6FA)
    val CloudBack = Color(0xFFB9C3D0)
    val CloudDark = Color(0xFF8E98A8)
    val Drop = Color(0xFF5AB4FF)
    val Bolt = Color(0xFFFFD54A)
    val Snow = Color(0xFFFFFFFF)
    val Fog = Color(0xFFD5DAE0)
}

fun DrawScope.drawWeatherIcon(condition: WeatherCondition, isDay: Boolean) {
    val s = size.minDimension
    fun p(x: Float, y: Float) = Offset(x * s, y * s)

    fun celestial(cx: Float, cy: Float, r: Float) =
        if (isDay) drawSun(p(cx, cy), r * s) else drawMoon(p(cx, cy), r * s)

    when (condition) {
        WeatherCondition.CLEAR -> celestial(0.5f, 0.5f, 0.46f)
        WeatherCondition.MOSTLY_CLEAR -> {
            celestial(0.42f, 0.42f, 0.38f)
            drawCloud(0.44f * s, 0.56f * s, 0.52f * s, IconColors.Cloud)
        }
        WeatherCondition.PARTLY_CLOUDY -> {
            celestial(0.36f, 0.36f, 0.32f)
            drawCloud(0.16f * s, 0.40f * s, 0.80f * s, IconColors.Cloud)
        }
        WeatherCondition.CLOUDY -> {
            drawCloud(0.32f * s, 0.20f * s, 0.62f * s, IconColors.CloudBack)
            drawCloud(0.06f * s, 0.38f * s, 0.80f * s, IconColors.Cloud)
        }
        WeatherCondition.FOG -> {
            drawCloud(0.12f * s, 0.12f * s, 0.76f * s, IconColors.CloudBack)
            listOf(0.68f, 0.80f, 0.92f).forEachIndexed { i, y ->
                val inset = if (i == 1) 0.08f else 0.15f
                drawLine(IconColors.Fog, p(inset, y), p(1f - inset, y), 0.07f * s, StrokeCap.Round)
            }
        }
        WeatherCondition.DRIZZLE -> {
            precipCloud(s, IconColors.Cloud)
            listOf(Offset(0.34f, 0.76f), Offset(0.52f, 0.86f), Offset(0.70f, 0.76f)).forEach {
                drawCircle(IconColors.Drop, 0.045f * s, Offset(it.x * s, it.y * s))
            }
        }
        WeatherCondition.LIGHT_RAIN -> {
            precipCloud(s, IconColors.Cloud)
            drops(s, listOf(0.40f, 0.62f), 0.84f)
        }
        WeatherCondition.RAIN -> {
            precipCloud(s, IconColors.Cloud)
            drops(s, listOf(0.30f, 0.50f, 0.70f), 0.84f)
        }
        WeatherCondition.HEAVY_RAIN -> {
            precipCloud(s, IconColors.CloudBack)
            drops(s, listOf(0.24f, 0.41f, 0.58f, 0.75f), 0.94f)
        }
        WeatherCondition.SLEET -> {
            precipCloud(s, IconColors.Cloud)
            drops(s, listOf(0.36f), 0.84f)
            flakes(s, listOf(Offset(0.66f, 0.78f)))
        }
        WeatherCondition.SNOW -> {
            precipCloud(s, IconColors.Cloud)
            flakes(s, listOf(Offset(0.30f, 0.74f), Offset(0.52f, 0.88f), Offset(0.72f, 0.74f)))
        }
        WeatherCondition.THUNDERSTORM -> {
            precipCloud(s, IconColors.CloudDark)
            drops(s, listOf(0.26f, 0.78f), 0.80f)
            val bolt = Path().apply {
                moveTo(0.56f * s, 0.54f * s)
                lineTo(0.38f * s, 0.78f * s)
                lineTo(0.50f * s, 0.78f * s)
                lineTo(0.42f * s, 0.98f * s)
                lineTo(0.68f * s, 0.69f * s)
                lineTo(0.55f * s, 0.69f * s)
                lineTo(0.64f * s, 0.54f * s)
                close()
            }
            drawPath(bolt, IconColors.Bolt)
        }
    }
}

private fun DrawScope.drawSun(center: Offset, radius: Float) {
    drawCircle(IconColors.Sun, radius * 0.55f, center)
    repeat(8) { i ->
        val a = Math.toRadians(i * 45.0)
        val dx = cos(a).toFloat()
        val dy = sin(a).toFloat()
        drawLine(
            color = IconColors.Sun,
            start = Offset(center.x + dx * radius * 0.74f, center.y + dy * radius * 0.74f),
            end = Offset(center.x + dx * radius * 0.98f, center.y + dy * radius * 0.98f),
            strokeWidth = radius * 0.13f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawMoon(center: Offset, radius: Float) {
    val r = radius * 0.72f
    val disc = Path().apply { addOval(Rect(center, r)) }
    val bite = Path().apply { addOval(Rect(Offset(center.x + r * 0.55f, center.y - r * 0.35f), r * 0.82f)) }
    drawPath(Path.combine(PathOperation.Difference, disc, bite), IconColors.Moon)
}

/** Cloud inside a box with top-left corner (left, top), width w and height 0.6·w. */
private fun DrawScope.drawCloud(left: Float, top: Float, w: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top + 0.32f * w),
        size = Size(w, 0.28f * w),
        cornerRadius = CornerRadius(0.14f * w),
    )
    drawCircle(color, 0.20f * w, Offset(left + 0.32f * w, top + 0.36f * w))
    drawCircle(color, 0.27f * w, Offset(left + 0.60f * w, top + 0.27f * w))
}

private fun DrawScope.precipCloud(s: Float, color: Color) = drawCloud(0.10f * s, 0.06f * s, 0.80f * s, color)

private fun DrawScope.drops(s: Float, xs: List<Float>, bottom: Float) {
    xs.forEach { x ->
        drawLine(
            color = IconColors.Drop,
            start = Offset(x * s, 0.66f * s),
            end = Offset((x - 0.06f) * s, bottom * s),
            strokeWidth = 0.075f * s,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.flakes(s: Float, points: List<Offset>) {
    points.forEach { pt ->
        drawCircle(IconColors.Snow, 0.055f * s, Offset(pt.x * s, pt.y * s))
    }
}
