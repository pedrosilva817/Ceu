package pt.ceu.app.ui.components

import android.provider.Settings
import androidx.compose.animation.Crossfade
import pt.ceu.app.data.prefs.PerformanceStore
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import java.util.Random
import kotlin.math.sin
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.theme.SkyColors

/**
 * Page background: a gradient that changes (with a transition) with the condition and time of day,
 * plus Canvas animations — stars, clouds, rain, snow, lightning and fog.
 * Honours the system "Remove animations" setting (stays static).
 *
 * Performance: the animated layer has its own graphics layer, so redrawing it every frame does not
 * re-record the cards scrolling above it, and every gradient is built once per size (drawWithCache)
 * instead of on every frame.
 */
@Composable
fun SkyBackground(kind: SkyKind, modifier: Modifier = Modifier) {
    val colors = skyColors(kind)
    val lite = PerformanceStore.liteMode
    val spec = tween<Color>(durationMillis = if (lite) 0 else 1200)
    val top by animateColorAsState(colors[0], spec, label = "skyTop")
    val middle by animateColorAsState(colors[1], spec, label = "skyMiddle")
    val bottom by animateColorAsState(colors[2], spec, label = "skyBottom")

    // Lite mode: the sky is drawn once (frozen particles) instead of on every frame.
    val animate = !lite && !rememberReduceMotion()
    val time = rememberSkyTime(animate)
    val particles = remember { SkyParticles(seed = 7) }

    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawRect(Brush.verticalGradient(listOf(top, middle, bottom))) },
    ) {
        Crossfade(targetState = kind, animationSpec = tween(if (lite) 0 else 1200), label = "skyParticles") { k ->
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer()
                    .drawWithCache {
                        val cache = SkyCache(size, particles, k)
                        // Only the draw phase reads the time: no recomposition per frame.
                        onDrawBehind { drawSky(k, time.value, particles, cache) }
                    },
            )
        }
    }
}

fun skyColors(kind: SkyKind): List<Color> = when (kind) {
    SkyKind.CLEAR_DAY, SkyKind.PARTLY_CLOUDY_DAY -> SkyColors.ClearDay
    SkyKind.CLEAR_NIGHT, SkyKind.PARTLY_CLOUDY_NIGHT -> SkyColors.ClearNight
    SkyKind.CLOUDY_DAY -> SkyColors.CloudyDay
    SkyKind.CLOUDY_NIGHT -> SkyColors.CloudyNight
    SkyKind.RAIN -> SkyColors.Rain
    SkyKind.THUNDER -> SkyColors.Thunder
    SkyKind.SNOW -> SkyColors.Snow
    SkyKind.FOG -> SkyColors.Fog
}

@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Seconds since start. Uses "infinite" frames so Compose tests are not blocked. */
@Composable
private fun rememberSkyTime(enabled: Boolean): State<Float> = produceState(0f, enabled) {
    if (!enabled) return@produceState
    var start = -1L
    while (true) {
        withInfiniteAnimationFrameNanos { now ->
            if (start < 0) start = now
            value = (now - start) / 1_000_000_000f
        }
    }
}

/** Fixed pseudo-random positions/speeds (the sky does not "jump" between recompositions). */
private class SkyParticles(seed: Long) {
    private val rnd = Random(seed)
    private fun floats(n: Int) = FloatArray(n) { rnd.nextFloat() }

    val starX = floats(STARS)
    val starY = floats(STARS)
    val starSize = floats(STARS)
    val starPhase = floats(STARS)

    val cloudX = floats(CLOUDS)
    val cloudY = floats(CLOUDS)
    val cloudSize = floats(CLOUDS)
    val cloudSpeed = floats(CLOUDS)

    // Rain: start position, vertical phase and speed/length/opacity variation per drop.
    val dropX = floats(DROPS)
    val dropPhase = floats(DROPS)
    val dropSpeed = floats(DROPS)
    val dropLength = floats(DROPS)
    val dropAlpha = floats(DROPS)

    val flakeX = floats(FLAKES)
    val flakeY = floats(FLAKES)
    val flakeSize = floats(FLAKES)
    val flakePhase = floats(FLAKES)

    companion object {
        const val STARS = 70
        const val CLOUDS = 6
        /** 0–109: far layer; 110–159: middle; 160–179: close to the "camera". */
        const val DROPS = 180
        const val FAR_END = 110
        const val MID_END = 160
        const val FLAKES = 90
    }
}

/** Cloud count and opacity for each sky (0 = no clouds). */
private fun cloudSpec(kind: SkyKind): Pair<Int, Float> = when (kind) {
    SkyKind.PARTLY_CLOUDY_DAY -> 3 to 0.22f
    SkyKind.PARTLY_CLOUDY_NIGHT -> 3 to 0.08f
    SkyKind.CLOUDY_DAY -> 6 to 0.22f
    SkyKind.CLOUDY_NIGHT -> 6 to 0.08f
    SkyKind.RAIN -> 5 to 0.10f
    SkyKind.THUNDER -> 5 to 0.08f
    SkyKind.SNOW -> 4 to 0.16f
    else -> 0 to 0f
}

/** A soft cloud is three "blobs": centre (fractions of the cloud box) and radius (fraction of its width). */
private val CloudBlobX = floatArrayOf(0.30f, 0.58f, 0.82f)
private val CloudBlobY = floatArrayOf(0.60f, 0.45f, 0.65f)
private val CloudBlobR = floatArrayOf(0.38f, 0.46f, 0.32f)

/** Parameters of each rain depth layer (fractions of the screen height). */
private class RainLayer(
    val speedMin: Float, val speedRange: Float,
    val lengthMin: Float, val lengthRange: Float,
    val widthDp: Float,
    val alphaMin: Float, val alphaRange: Float,
    val blurred: Boolean,
)

private val FarRain = RainLayer(0.85f, 0.25f, 0.025f, 0.02f, 0.8f, 0.10f, 0.12f, blurred = false)
private val MidRain = RainLayer(1.35f, 0.35f, 0.06f, 0.04f, 1.3f, 0.16f, 0.14f, blurred = false)
private val NearRain = RainLayer(2.1f, 0.5f, 0.15f, 0.10f, 2.6f, 0.07f, 0.06f, blurred = true)

private fun rainLayer(i: Int) = when {
    i < SkyParticles.FAR_END -> FarRain
    i < SkyParticles.MID_END -> MidRain
    else -> NearRain
}

/** Wind lean: horizontal shift per unit of fall. */
private const val RAIN_LEAN = 0.10f
private val RainColor = Color(0xFFDCE7F5)

/**
 * Everything that only depends on the size and the kind of sky, built once instead of per frame.
 * Gradients are defined around (0, 0) and drawn after a translate, so they can be reused while moving.
 */
private class SkyCache(size: Size, p: SkyParticles, kind: SkyKind) {
    val width = size.width
    val height = size.height

    val sunRadius = width * 0.75f
    val sunBrush = Brush.radialGradient(
        listOf(Color.White.copy(alpha = 0.28f), Color(0x33FFF3C4), Color.Transparent),
        center = Offset.Zero,
        radius = sunRadius,
    )

    val cloudCount: Int
    val cloudWidth: FloatArray
    val cloudBrushes: Array<Array<Brush>>

    init {
        val (count, alpha) = cloudSpec(kind)
        cloudCount = count
        cloudWidth = FloatArray(count) { i -> width * (0.55f + 0.45f * p.cloudSize[i]) }
        cloudBrushes = Array(count) { i ->
            Array(3) { b ->
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = alpha * 0.5f), Color.Transparent),
                    center = Offset.Zero,
                    radius = CloudBlobR[b] * cloudWidth[i] * 0.6f,
                )
            }
        }
    }

    private val hasRain = kind == SkyKind.RAIN || kind == SkyKind.THUNDER
    val dropDp = size.minDimension / 400f * 1.1f
    val dropLength = FloatArray(if (hasRain) SkyParticles.DROPS else 0) { i ->
        val layer = rainLayer(i)
        height * (layer.lengthMin + layer.lengthRange * p.dropLength[i])
    }
    val dropSpeed = FloatArray(dropLength.size) { i ->
        val layer = rainLayer(i)
        height * (layer.speedMin + layer.speedRange * p.dropSpeed[i])
    }
    /** Drop vector from its tail (0, 0) to its head. */
    val dropHead = Array(dropLength.size) { i -> Offset(-dropLength[i] * RAIN_LEAN, dropLength[i]) }
    /** Fading trail: transparent at the tail, the drop's opacity at the head. */
    val dropBrush = Array(dropLength.size) { i ->
        val layer = rainLayer(i)
        val alpha = layer.alphaMin + layer.alphaRange * p.dropAlpha[i]
        Brush.linearGradient(
            listOf(RainColor.copy(alpha = 0f), RainColor.copy(alpha = alpha)),
            start = Offset.Zero,
            end = dropHead[i],
        )
    }
    val mistBrush = Brush.verticalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.07f)),
        startY = height * 0.6f,
        endY = height,
    )

    val fogBrushes = Array(if (kind == SkyKind.FOG) FOG_BANDS else 0) { i ->
        val y = height * (0.18f + 0.15f * i)
        Brush.verticalGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent),
            startY = y,
            endY = y + height * 0.12f,
        )
    }

    companion object {
        const val FOG_BANDS = 5
    }
}

private fun DrawScope.drawSky(kind: SkyKind, t: Float, p: SkyParticles, c: SkyCache) {
    when (kind) {
        SkyKind.CLEAR_DAY, SkyKind.PARTLY_CLOUDY_DAY -> sunGlow(t, c)
        SkyKind.CLEAR_NIGHT -> stars(t, p, 1f)
        SkyKind.PARTLY_CLOUDY_NIGHT -> stars(t, p, 0.6f)
        else -> Unit
    }
    clouds(t, p, c)
    when (kind) {
        SkyKind.RAIN -> rain(t, p, c, density = 0.8f)
        SkyKind.THUNDER -> {
            rain(t, p, c, density = 1f)
            lightning(t)
        }
        SkyKind.SNOW -> snow(t, p)
        SkyKind.FOG -> fog(t, c)
        else -> Unit
    }
}

private fun DrawScope.sunGlow(t: Float, c: SkyCache) {
    translate(c.width * 0.82f, c.height * 0.06f) {
        scale(1f + 0.03f * sin(t * 0.6f), pivot = Offset.Zero) {
            drawCircle(c.sunBrush, radius = c.sunRadius, center = Offset.Zero)
        }
    }
}

private fun DrawScope.stars(t: Float, p: SkyParticles, intensity: Float) {
    val unit = size.minDimension / 400f
    for (i in 0 until SkyParticles.STARS) {
        val twinkle = 0.5f + 0.5f * sin(t * (0.8f + p.starPhase[i] * 1.6f) + p.starPhase[i] * 6.28f)
        drawCircle(
            color = Color.White.copy(alpha = (0.25f + 0.65f * twinkle) * intensity),
            radius = (0.6f + p.starSize[i] * 1.3f) * unit,
            center = Offset(p.starX[i] * size.width, p.starY[i] * size.height * 0.62f),
        )
    }
}

private fun DrawScope.clouds(t: Float, p: SkyParticles, c: SkyCache) {
    for (i in 0 until c.cloudCount) {
        val w = c.cloudWidth[i]
        val h = w * 0.35f
        val travel = c.width + w
        val speed = c.width * (0.006f + 0.010f * p.cloudSpeed[i]) // fraction of the screen per second
        val x = ((p.cloudX[i] * travel + t * speed) % travel) - w
        val y = c.height * (0.02f + 0.32f * p.cloudY[i])
        for (b in 0 until 3) {
            translate(x + CloudBlobX[b] * w, y + CloudBlobY[b] * h) {
                drawCircle(c.cloudBrushes[i][b], radius = CloudBlobR[b] * w * 0.6f, center = Offset.Zero)
            }
        }
    }
}

/**
 * Rain in three layers: distant drops are short, thin and slow; close ones are long,
 * fast and blurred. Each drop has a fading trail and changes horizontal position every
 * cycle, so the pattern does not repeat. Nothing is allocated per frame.
 */
private fun DrawScope.rain(t: Float, p: SkyParticles, c: SkyCache, density: Float) {
    val h = c.height
    val w = c.width
    for (i in c.dropLength.indices) {
        // At lower density, skip some drops in each layer.
        if ((i * 0.618034f) % 1f > density) continue
        val layer = rainLayer(i)
        val len = c.dropLength[i]
        val travel = h + len
        val progress = p.dropPhase[i] * travel + t * c.dropSpeed[i]
        val cycle = (progress / travel).toInt()
        val y = progress % travel - len
        // New horizontal position each cycle (golden-ratio sequence).
        val xFrac = (p.dropX[i] + cycle * 0.618034f) % 1f
        val x = xFrac * (w + h * RAIN_LEAN)
        translate(x - y * RAIN_LEAN, y) {
            if (layer.blurred) {
                // "Out of focus" drop: a wide, faint halo under a thinner stroke.
                drawLine(
                    c.dropBrush[i], Offset.Zero, c.dropHead[i],
                    strokeWidth = layer.widthDp * 3f * c.dropDp, cap = StrokeCap.Round, alpha = 0.35f,
                )
            }
            drawLine(c.dropBrush[i], Offset.Zero, c.dropHead[i], strokeWidth = layer.widthDp * c.dropDp, cap = StrokeCap.Round)
        }
    }
    // Rain mist near the ground.
    drawRect(c.mistBrush, topLeft = Offset(0f, h * 0.6f), size = Size(w, h * 0.4f))
}

private fun DrawScope.snow(t: Float, p: SkyParticles) {
    val unit = size.minDimension / 400f
    for (i in 0 until SkyParticles.FLAKES) {
        val speed = size.height * (0.04f + 0.06f * p.flakeSize[i])
        val y = (p.flakeY[i] * size.height + t * speed) % size.height
        val sway = sin(t * 0.8f + p.flakePhase[i] * 6.28f) * 10f * unit
        drawCircle(
            color = Color.White.copy(alpha = 0.55f + 0.35f * p.flakeSize[i]),
            radius = (1.2f + 2.2f * p.flakeSize[i]) * unit,
            center = Offset(p.flakeX[i] * size.width + sway, y),
        )
    }
}

/** A flash every ~7 s (double, like lightning). */
private fun DrawScope.lightning(t: Float) {
    val phase = t % 7f
    val alpha = when {
        phase < 0.12f -> 0.35f * (1f - phase / 0.12f)
        phase in 0.22f..0.30f -> 0.18f
        else -> 0f
    }
    if (alpha > 0f) drawRect(Color.White.copy(alpha = alpha))
}

private fun DrawScope.fog(t: Float, c: SkyCache) {
    for (i in c.fogBrushes.indices) {
        val dx = sin(t * 0.05f + i * 1.3f) * c.width * 0.2f
        val y = c.height * (0.18f + 0.15f * i)
        drawOval(
            brush = c.fogBrushes[i],
            topLeft = Offset(-c.width * 0.3f + dx, y),
            size = Size(c.width * 1.6f, c.height * 0.12f),
        )
    }
}
