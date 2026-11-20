package pt.ceu.app.ui.components

import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import java.util.Random
import kotlin.math.sin
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.theme.SkyColors

/**
 * Fundo da página: gradiente que muda (com transição) consoante a condição e a hora,
 * mais animações em Canvas — estrelas, nuvens, chuva, neve, relâmpagos e nevoeiro.
 * Respeita "Remover animações" do sistema (fica estático).
 */
@Composable
fun SkyBackground(kind: SkyKind, modifier: Modifier = Modifier) {
    val colors = skyColors(kind)
    val spec = tween<Color>(durationMillis = 1200)
    val top by animateColorAsState(colors[0], spec, label = "skyTop")
    val middle by animateColorAsState(colors[1], spec, label = "skyMiddle")
    val bottom by animateColorAsState(colors[2], spec, label = "skyBottom")

    val animate = !rememberReduceMotion()
    val time = rememberSkyTime(animate)
    val particles = remember { SkyParticles(seed = 7) }

    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawRect(Brush.verticalGradient(listOf(top, middle, bottom))) },
    ) {
        Crossfade(targetState = kind, animationSpec = tween(1200), label = "skyParticles") { k ->
            Canvas(Modifier.fillMaxSize()) { drawSky(k, time.value, particles) }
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

/** Segundos desde o início. Usa frames "infinitos" para não bloquear os testes de Compose. */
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

/** Posições/velocidades pseudo-aleatórias fixas (o céu não "salta" entre recomposições). */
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

    val dropX = floats(DROPS)
    val dropY = floats(DROPS)
    val dropSpeed = floats(DROPS)

    val flakeX = floats(FLAKES)
    val flakeY = floats(FLAKES)
    val flakeSize = floats(FLAKES)
    val flakePhase = floats(FLAKES)

    companion object {
        const val STARS = 70
        const val CLOUDS = 6
        const val DROPS = 140
        const val FLAKES = 90
    }
}

private fun DrawScope.drawSky(kind: SkyKind, t: Float, p: SkyParticles) {
    when (kind) {
        SkyKind.CLEAR_DAY -> sunGlow(t)
        SkyKind.CLEAR_NIGHT -> stars(t, p, 1f)
        SkyKind.PARTLY_CLOUDY_DAY -> {
            sunGlow(t)
            clouds(t, p, count = 3, alpha = 0.22f)
        }
        SkyKind.PARTLY_CLOUDY_NIGHT -> {
            stars(t, p, 0.6f)
            clouds(t, p, count = 3, alpha = 0.08f)
        }
        SkyKind.CLOUDY_DAY -> clouds(t, p, count = 6, alpha = 0.22f)
        SkyKind.CLOUDY_NIGHT -> clouds(t, p, count = 6, alpha = 0.08f)
        SkyKind.RAIN -> {
            clouds(t, p, count = 5, alpha = 0.12f)
            rain(t, p, count = 110)
        }
        SkyKind.THUNDER -> {
            clouds(t, p, count = 5, alpha = 0.10f)
            rain(t, p, count = 140)
            lightning(t)
        }
        SkyKind.SNOW -> {
            clouds(t, p, count = 4, alpha = 0.16f)
            snow(t, p)
        }
        SkyKind.FOG -> fog(t)
    }
}

private fun DrawScope.sunGlow(t: Float) {
    val center = Offset(size.width * 0.82f, size.height * 0.06f)
    val radius = size.width * 0.75f * (1f + 0.03f * sin(t * 0.6f))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.28f), Color(0x33FFF3C4), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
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

private fun DrawScope.clouds(t: Float, p: SkyParticles, count: Int, alpha: Float) {
    for (i in 0 until count.coerceAtMost(SkyParticles.CLOUDS)) {
        val w = size.width * (0.55f + 0.45f * p.cloudSize[i])
        val travel = size.width + w
        val speed = size.width * (0.006f + 0.010f * p.cloudSpeed[i]) // fração do ecrã por segundo
        val x = ((p.cloudX[i] * travel + t * speed) % travel) - w
        val y = size.height * (0.02f + 0.32f * p.cloudY[i])
        softCloud(Offset(x, y), w, alpha)
    }
}

/** Nuvem difusa feita de três "bolhas" com gradiente radial. */
private fun DrawScope.softCloud(topLeft: Offset, w: Float, alpha: Float) {
    val h = w * 0.35f
    listOf(
        Offset(0.30f, 0.60f) to 0.38f,
        Offset(0.58f, 0.45f) to 0.46f,
        Offset(0.82f, 0.65f) to 0.32f,
    ).forEach { (rel, r) ->
        val c = Offset(topLeft.x + rel.x * w, topLeft.y + rel.y * h)
        val radius = r * w * 0.6f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = alpha * 0.5f), Color.Transparent),
                center = c,
                radius = radius,
            ),
            radius = radius,
            center = c,
        )
    }
}

private fun DrawScope.rain(t: Float, p: SkyParticles, count: Int) {
    val len = size.height * 0.035f
    val slant = len * 0.18f
    val stroke = size.minDimension / 300f
    for (i in 0 until count.coerceAtMost(SkyParticles.DROPS)) {
        val speed = size.height * (0.9f + 0.7f * p.dropSpeed[i])
        val y = ((p.dropY[i] * (size.height + len) + t * speed) % (size.height + len)) - len
        val x = p.dropX[i] * (size.width + slant)
        drawLine(
            color = Color(0xFFCFE3FF).copy(alpha = 0.35f + 0.25f * p.dropSpeed[i]),
            start = Offset(x, y),
            end = Offset(x - slant, y + len),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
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

/** Clarão a cada ~7 s (duplo, como um relâmpago). */
private fun DrawScope.lightning(t: Float) {
    val phase = t % 7f
    val alpha = when {
        phase < 0.12f -> 0.35f * (1f - phase / 0.12f)
        phase in 0.22f..0.30f -> 0.18f
        else -> 0f
    }
    if (alpha > 0f) drawRect(Color.White.copy(alpha = alpha))
}

private fun DrawScope.fog(t: Float) {
    for (i in 0 until 5) {
        val w = size.width * 1.6f
        val h = size.height * 0.12f
        val dx = sin(t * 0.05f + i * 1.3f) * size.width * 0.2f
        val y = size.height * (0.18f + 0.15f * i)
        drawOval(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent),
                startY = y,
                endY = y + h,
            ),
            topLeft = Offset(-size.width * 0.3f + dx, y),
            size = Size(w, h),
        )
    }
}
