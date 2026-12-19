package pt.ceu.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import pt.ceu.app.data.prefs.DisplayStore
import pt.ceu.app.data.prefs.IconSet
import pt.ceu.app.data.prefs.PerformanceStore
import pt.ceu.app.domain.model.WeatherCondition

/**
 * Line-style condition icons (original design), gently animated: the sun's rays turn,
 * clouds drift, rain and snow fall, lightning flickers. Lite mode draws them still.
 * All coordinates are fractions of the icon's side.
 */
@Composable
fun WeatherIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contentDescription: String? = null,
    set: IconSet = DisplayStore.iconSet,
) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    if (PerformanceStore.liteMode) {
        Canvas(modifier.size(size).then(semantics)) { drawWeatherIcon(condition, isDay, set = set) }
        return
    }
    val clock = rememberInfiniteTransition(label = "icon")
    // One loop every 4 s; the value is read while drawing, so only the canvas redraws.
    val phase = clock.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier.size(size).then(semantics)) { drawWeatherIcon(condition, isDay, phase.value, set) }
}

/** Colours of one icon set; [cloudFill] and [moonFill] are the opacity of the shapes' insides. */
private class IconPalette(
    val sun: Color,
    val sunCore: Color,
    val moon: Color,
    val moonFill: Float,
    val cloud: Color,
    val cloudBack: Color,
    val cloudDark: Color,
    val cloudFill: Float,
    val drop: Color,
    val bolt: Color,
    val snow: Color,
    val fog: Color,
)

private val LineColour = IconPalette(
    sun = Color(0xFFFFB547), sunCore = Color(0x33FFB547), moon = Color(0xFFE6E3F0), moonFill = 0.18f,
    cloud = Color(0xFFE4E7EC), cloudBack = Color(0xFF9AA3B0), cloudDark = Color(0xFFB3BAC4), cloudFill = 0.10f,
    drop = Color(0xFF5AB4FF), bolt = Color(0xFFFFD54A), snow = Color.White, fog = Color(0xFFC9CED6),
)

private val LineWhite = IconPalette(
    sun = Color.White, sunCore = Color(0x1FFFFFFF), moon = Color.White, moonFill = 0.10f,
    cloud = Color.White, cloudBack = Color(0xFFAEB4BD), cloudDark = Color(0xFFD5D9DE), cloudFill = 0.06f,
    drop = Color.White, bolt = Color.White, snow = Color.White, fog = Color(0xFFD5D9DE),
)

private val Filled = IconPalette(
    sun = Color(0xFFFFB13B), sunCore = Color(0xFFFFC85C), moon = Color(0xFFDCD6F0), moonFill = 1f,
    cloud = Color(0xFFEDEFF2), cloudBack = Color(0xFFA3ABB7), cloudDark = Color(0xFF8E96A2), cloudFill = 1f,
    drop = Color(0xFF4AA8FF), bolt = Color(0xFFFFCF33), snow = Color.White, fog = Color(0xFFC9CED6),
)

private fun palette(set: IconSet) = when (set) {
    IconSet.LINE_COLOUR -> LineColour
    IconSet.LINE_WHITE -> LineWhite
    IconSet.FILLED -> Filled
}

/** [t] is the animation phase, 0..1 (0 = still picture, used by the widget). */
fun DrawScope.drawWeatherIcon(condition: WeatherCondition, isDay: Boolean, t: Float = 0f, set: IconSet = DisplayStore.iconSet) {
    val p = palette(set)
    val s = size.minDimension
    val line = 0.042f * s
    val wave = sin(2 * PI * t).toFloat()
    val drift = wave * 0.025f * s

    fun celestial(cx: Float, cy: Float, r: Float, behind: Path? = null) {
        val draw: DrawScope.() -> Unit = {
            if (isDay) drawSun(Offset(cx * s, cy * s), r * s, line, t, p) else drawMoon(Offset(cx * s, cy * s), r * s, line, wave, p)
        }
        if (behind == null) draw() else clipPath(behind, ClipOp.Difference) { draw() }
    }

    when (condition) {
        WeatherCondition.CLEAR -> celestial(0.5f, 0.5f, 0.44f)
        WeatherCondition.MOSTLY_CLEAR -> {
            val cloud = cloudPath(0.40f * s + drift, 0.50f * s, 0.56f * s)
            celestial(0.40f, 0.40f, 0.34f, behind = cloud.outset(line * 1.6f))
            strokeCloud(cloud, p.cloud, line, p.cloudFill)
        }
        WeatherCondition.PARTLY_CLOUDY -> {
            val cloud = cloudPath(0.18f * s + drift, 0.38f * s, 0.78f * s)
            celestial(0.36f, 0.34f, 0.30f, behind = cloud.outset(line * 1.6f))
            strokeCloud(cloud, p.cloud, line, p.cloudFill)
        }
        WeatherCondition.CLOUDY -> {
            val front = cloudPath(0.06f * s + drift, 0.38f * s, 0.80f * s)
            val back = cloudPath(0.34f * s - drift * 0.6f, 0.16f * s, 0.60f * s)
            clipPath(front.outset(line * 1.6f), ClipOp.Difference) { strokeCloud(back, p.cloudBack, line, p.cloudFill) }
            strokeCloud(front, p.cloud, line, p.cloudFill)
        }
        WeatherCondition.FOG -> {
            strokeCloud(cloudPath(0.14f * s, 0.10f * s, 0.72f * s), p.cloudBack, line, p.cloudFill)
            listOf(0.68f, 0.80f, 0.92f).forEachIndexed { i, y ->
                val inset = if (i == 1) 0.08f else 0.16f
                val shift = (if (i % 2 == 0) wave else -wave) * 0.05f
                drawLine(p.fog, Offset((inset + shift) * s, y * s), Offset((1f - inset + shift) * s, y * s), line, StrokeCap.Round)
            }
        }
        WeatherCondition.DRIZZLE -> {
            precipCloud(s, p.cloud, line, drift, p.cloudFill)
            falling(listOf(0.34f, 0.52f, 0.70f), t, s) { x, y, a -> drawCircle(p.drop.copy(alpha = a), 0.032f * s, Offset(x, y)) }
        }
        WeatherCondition.LIGHT_RAIN -> {
            precipCloud(s, p.cloud, line, drift, p.cloudFill)
            falling(listOf(0.40f, 0.62f), t, s) { x, y, a -> streak(x, y, 0.12f * s, line, a, p.drop) }
        }
        WeatherCondition.RAIN -> {
            precipCloud(s, p.cloud, line, drift, p.cloudFill)
            falling(listOf(0.30f, 0.50f, 0.70f), t, s) { x, y, a -> streak(x, y, 0.15f * s, line, a, p.drop) }
        }
        WeatherCondition.HEAVY_RAIN -> {
            precipCloud(s, p.cloudDark, line, drift, p.cloudFill)
            falling(listOf(0.24f, 0.41f, 0.58f, 0.75f), t * 1.6f, s) { x, y, a -> streak(x, y, 0.18f * s, line, a, p.drop) }
        }
        WeatherCondition.SLEET -> {
            precipCloud(s, p.cloud, line, drift, p.cloudFill)
            falling(listOf(0.36f), t, s) { x, y, a -> streak(x, y, 0.13f * s, line, a, p.drop) }
            falling(listOf(0.66f), t + 0.5f, s) { x, y, a -> flake(x + wave * 0.02f * s, y, 0.06f * s, a, p.snow) }
        }
        WeatherCondition.SNOW -> {
            precipCloud(s, p.cloud, line, drift, p.cloudFill)
            falling(listOf(0.30f, 0.52f, 0.72f), t * 0.6f, s) { x, y, a -> flake(x + wave * 0.03f * s, y, 0.065f * s, a, p.snow) }
        }
        WeatherCondition.THUNDERSTORM -> {
            precipCloud(s, p.cloudDark, line, drift, p.cloudFill)
            falling(listOf(0.26f, 0.80f), t, s) { x, y, a -> streak(x, y, 0.13f * s, line, a, p.drop) }
            // Two quick flickers per loop.
            val flash = if (t == 0f || t in 0.10f..0.16f || t in 0.22f..0.26f || t > 0.5f) 1f else 0.35f
            val bolt = Path().apply {
                moveTo(0.56f * s, 0.54f * s)
                lineTo(0.40f * s, 0.77f * s)
                lineTo(0.51f * s, 0.77f * s)
                lineTo(0.43f * s, 0.97f * s)
                lineTo(0.66f * s, 0.69f * s)
                lineTo(0.55f * s, 0.69f * s)
                lineTo(0.63f * s, 0.54f * s)
                close()
            }
            drawPath(bolt, p.bolt.copy(alpha = flash))
        }
    }
}

private fun DrawScope.drawSun(center: Offset, radius: Float, line: Float, t: Float, p: IconPalette) {
    drawCircle(p.sunCore, radius * 0.42f, center)
    drawCircle(p.sun, radius * 0.42f, center, style = Stroke(line))
    val pulse = 1f + 0.06f * sin(4 * PI * t).toFloat()
    rotate(degrees = t * 45f, pivot = center) {
        repeat(8) { i ->
            val a = i * PI / 4
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color = p.sun,
                start = Offset(center.x + dx * radius * 0.64f, center.y + dy * radius * 0.64f),
                end = Offset(center.x + dx * radius * 0.92f * pulse, center.y + dy * radius * 0.92f * pulse),
                strokeWidth = line,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawMoon(center: Offset, radius: Float, line: Float, wave: Float, p: IconPalette) {
    val r = radius * 0.70f
    val disc = Path().apply { addOval(Rect(center, r)) }
    val bite = Path().apply { addOval(Rect(Offset(center.x + r * 0.55f, center.y - r * 0.35f), r * 0.82f)) }
    val crescent = Path.combine(PathOperation.Difference, disc, bite)
    rotate(degrees = wave * 6f, pivot = center) {
        drawPath(crescent, p.moon.copy(alpha = p.moonFill))
        drawPath(crescent, p.moon, style = Stroke(line, join = StrokeJoin.Round))
    }
}

/** Cloud outline inside a box with top-left corner (left, top), width w and height 0.6·w. */
private fun cloudPath(left: Float, top: Float, w: Float): Path {
    val base = Path().apply {
        addRoundRect(RoundRect(Rect(Offset(left, top + 0.32f * w), androidx.compose.ui.geometry.Size(w, 0.28f * w)), CornerRadius(0.14f * w)))
    }
    val small = Path().apply { addOval(Rect(Offset(left + 0.32f * w, top + 0.36f * w), 0.20f * w)) }
    val big = Path().apply { addOval(Rect(Offset(left + 0.60f * w, top + 0.27f * w), 0.27f * w)) }
    return Path.combine(PathOperation.Union, Path.combine(PathOperation.Union, base, small), big)
}

/** The same cloud grown a little, used to keep what is behind it clear of the outline. */
private fun Path.outset(by: Float): Path {
    val b = getBounds()
    val scale = (b.width + 2 * by) / b.width
    val out = Path()
    out.addPath(this)
    out.transform(androidx.compose.ui.graphics.Matrix().apply {
        translate(b.center.x, b.center.y)
        scale(scale, scale)
        translate(-b.center.x, -b.center.y)
    })
    return out
}

private fun DrawScope.strokeCloud(path: Path, color: Color, line: Float, fill: Float) {
    drawPath(path, color.copy(alpha = fill))
    drawPath(path, color, style = Stroke(line, join = StrokeJoin.Round))
}

private fun DrawScope.precipCloud(s: Float, color: Color, line: Float, drift: Float, fill: Float) =
    strokeCloud(cloudPath(0.10f * s + drift * 0.5f, 0.04f * s, 0.80f * s), color, line, fill)

/**
 * Drops falling under the cloud, from 0.62 to 0.98 of the side, fading near the bottom.
 * Each column starts at a different point so they never fall in step.
 */
private inline fun DrawScope.falling(xs: List<Float>, t: Float, s: Float, draw: DrawScope.(x: Float, y: Float, alpha: Float) -> Unit) {
    xs.forEachIndexed { i, x ->
        val p = ((t + i * 0.37f) % 1f + 1f) % 1f
        val y = 0.62f + p * 0.30f
        val alpha = if (p > 0.75f) (1f - p) / 0.25f else 1f
        translate(left = -p * 0.06f * s) { draw(x * s, y * s, alpha) }
    }
}

private fun DrawScope.streak(x: Float, y: Float, length: Float, line: Float, alpha: Float, color: Color) {
    drawLine(color.copy(alpha = alpha), Offset(x, y), Offset(x - length * 0.35f, y + length), line, StrokeCap.Round)
}

private fun DrawScope.flake(x: Float, y: Float, r: Float, alpha: Float, color: Color) {
    val c = color.copy(alpha = alpha)
    repeat(3) { i ->
        val a = i * PI / 3
        val dx = (cos(a) * r).toFloat()
        val dy = (sin(a) * r).toFloat()
        drawLine(c, Offset(x - dx, y - dy), Offset(x + dx, y + dy), r * 0.32f, StrokeCap.Round)
    }
}
