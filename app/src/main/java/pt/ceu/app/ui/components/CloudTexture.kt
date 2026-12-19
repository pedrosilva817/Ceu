package pt.ceu.app.ui.components

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Random
import kotlin.math.floor
import kotlin.math.pow
import pt.ceu.app.ui.common.SkyKind

/**
 * Clouds seen from below, made on the device: tileable fractal noise turned into soft cloud
 * shapes with white edges and greyer, denser middles. One texture per kind of sky, kept in memory.
 * Generation takes a fraction of a second, so callers run [get] off the main thread.
 */
object CloudTextures {

    const val SIZE = 400

    private val cache = HashMap<SkyKind, ImageBitmap?>()

    /** Already made, or null (also null for skies without clouds). */
    @Synchronized
    fun cached(kind: SkyKind): ImageBitmap? = cache[kind]

    @Synchronized
    fun isReady(kind: SkyKind): Boolean = cache.containsKey(kind)

    /** Makes (or returns) the texture. */
    fun get(kind: SkyKind): ImageBitmap? {
        synchronized(this) { if (cache.containsKey(kind)) return cache[kind] }
        val made = style(kind)?.let(::make)
        synchronized(this) { cache[kind] = made }
        return made
    }

    /** How much sky is covered and the colours of the edges and the dense middles. */
    private class Style(val coverage: Float, val softness: Float, val edge: Int, val core: Int, val alpha: Float)

    private fun style(kind: SkyKind): Style? = when (kind) {
        SkyKind.CLEAR_DAY -> Style(0.16f, 0.18f, 0xFFFFFF, 0xE8EDF3, 0.85f)
        SkyKind.PARTLY_CLOUDY_DAY -> Style(0.42f, 0.16f, 0xFFFFFF, 0x9DA4AE, 1f)
        SkyKind.CLOUDY_DAY -> Style(0.68f, 0.18f, 0xF4F6F8, 0x8C939D, 1f)
        SkyKind.RAIN -> Style(0.80f, 0.22f, 0xC9CED5, 0x5F6670, 1f)
        SkyKind.THUNDER -> Style(0.86f, 0.22f, 0xA9AFB8, 0x434952, 1f)
        SkyKind.SNOW -> Style(0.76f, 0.24f, 0xF2F4F7, 0xA8AFB8, 1f)
        SkyKind.FOG -> Style(0.85f, 0.45f, 0xE6E8EB, 0xC5CAD0, 0.85f)
        SkyKind.CLEAR_NIGHT -> Style(0.14f, 0.20f, 0x6E7788, 0x3A414D, 0.45f)
        SkyKind.PARTLY_CLOUDY_NIGHT -> Style(0.38f, 0.18f, 0x8A93A3, 0x3A414D, 0.75f)
        SkyKind.CLOUDY_NIGHT -> Style(0.66f, 0.20f, 0x7C8494, 0x323843, 0.85f)
    }

    private fun make(st: Style): ImageBitmap {
        val n = SIZE
        val noise = Fbm(seed = 11, basePeriod = 4, octaves = 6)
        val warp = Fbm(seed = 29, basePeriod = 3, octaves = 3)
        val pixels = IntArray(n * n)
        // The threshold that leaves about [coverage] of the sky covered (fBm sits around 0.5).
        val threshold = 0.5f + (0.5f - st.coverage) * 0.62f
        for (y in 0 until n) {
            for (x in 0 until n) {
                val u = x.toFloat() / n
                val v = y.toFloat() / n
                // A little domain warping makes the shapes billow instead of looking like plain noise.
                val wu = u + (warp.at(u, v) - 0.5f) * 0.12f
                val wv = v + (warp.at(u + 0.37f, v + 0.61f) - 0.5f) * 0.12f
                val d = noise.at(wu, wv)
                val a = smooth(threshold - st.softness * 0.5f, threshold + st.softness, d)
                if (a <= 0f) continue
                // Denser = thicker cloud = greyer when seen from below.
                val depth = smooth(threshold, threshold + 0.30f, d).pow(0.8f)
                val r = lerp((st.edge shr 16) and 0xFF, (st.core shr 16) and 0xFF, depth)
                val g = lerp((st.edge shr 8) and 0xFF, (st.core shr 8) and 0xFF, depth)
                val b = lerp(st.edge and 0xFF, st.core and 0xFF, depth)
                val alpha = (a * st.alpha * 255).toInt().coerceIn(0, 255)
                pixels[y * n + x] = (alpha shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, n, 0, 0, n, n)
        return bitmap.asImageBitmap()
    }

    private fun smooth(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private fun lerp(a: Int, b: Int, t: Float) = (a + (b - a) * t).toInt().coerceIn(0, 255)
}

/** Tileable fractal value noise on the unit square (wraps at 0 and 1), values 0..1. */
private class Fbm(seed: Long, private val basePeriod: Int, private val octaves: Int) {
    private val grids: Array<FloatArray>

    init {
        val rnd = Random(seed)
        grids = Array(octaves) { o ->
            val p = basePeriod shl o
            FloatArray(p * p) { rnd.nextFloat() }
        }
    }

    fun at(u: Float, v: Float): Float {
        var sum = 0f
        var amp = 0.5f
        var total = 0f
        for (o in 0 until octaves) {
            sum += amp * value(grids[o], basePeriod shl o, u, v)
            total += amp
            amp *= 0.52f
        }
        return sum / total
    }

    private fun value(grid: FloatArray, p: Int, u: Float, v: Float): Float {
        val x = u * p
        val y = v * p
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        fun g(ix: Int, iy: Int) = grid[Math.floorMod(iy, p) * p + Math.floorMod(ix, p)]
        val sx = fx * fx * (3 - 2 * fx)
        val sy = fy * fy * (3 - 2 * fy)
        val top = g(x0, y0) + (g(x0 + 1, y0) - g(x0, y0)) * sx
        val bottom = g(x0, y0 + 1) + (g(x0 + 1, y0 + 1) - g(x0, y0 + 1)) * sx
        return top + (bottom - top) * sy
    }
}
