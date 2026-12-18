package pt.ceu.app.ui.compare

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import pt.ceu.app.ui.common.UnitFormatter

/** Series colours (good contrast on a dark background). */
val SeriesColors = listOf(
    Color(0xFF4FC3F7),
    Color(0xFFFFB74D),
    Color(0xFF81C784),
    Color(0xFFE57373),
    Color(0xFFBA68C8),
)

fun seriesColor(index: Int): Color = SeriesColors[index.mod(SeriesColors.size)]

/** Alternating dash styles, for people who cannot tell colours apart easily. */
private fun dashFor(index: Int): PathEffect? = when (index.mod(3)) {
    1 -> PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
    2 -> PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
    else -> null
}

private val AxisStyle = TextStyle(fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))

@Composable
fun ComparisonChart(chart: ChartUi, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val ticks = remember(chart.yMin, chart.yMax, chart.kind) { niceTicks(chart.yMin, chart.yMax, chart.kind == ChartKind.BAR) }
    val axisWidth = 40.dp
    val chartHeight = 220.dp
    val labelArea = 22.dp
    val scroll = rememberScrollState()

    // Shows the point of largest divergence when the chart is wider than the screen.
    LaunchedEffect(chart.highlightIndex, chart.xLabels.size) {
        val idx = chart.highlightIndex ?: return@LaunchedEffect
        val stepPx = with(density) { stepFor(chart).toPx() }
        scroll.animateScrollTo((idx * stepPx - stepPx * 3).roundToInt().coerceAtLeast(0))
    }

    Box(modifier.semantics { contentDescription = chart.contentDescription }) {
        Row {
            // Fixed Y axis
            Canvas(Modifier.width(axisWidth).height(chartHeight + labelArea)) {
                val plotH = chartHeight.toPx()
                ticks.forEach { v ->
                    val y = yFor(v, ticks, plotH)
                    val layout = measurer.measure(formatTick(v, chart.unit), AxisStyle)
                    drawText(layout, topLeft = Offset(size.width - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2f))
                }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val step = stepFor(chart)
                val contentWidth = maxOf(maxWidth, step * chart.xLabels.size)
                Box(Modifier.horizontalScroll(scroll)) {
                    Canvas(Modifier.width(contentWidth).height(chartHeight + labelArea)) {
                        val plotH = chartHeight.toPx()
                        val n = chart.xLabels.size.coerceAtLeast(1)
                        val stepPx = size.width / n
                        fun xCenter(i: Int) = stepPx * i + stepPx / 2f

                        // Grid
                        ticks.forEach { v ->
                            val y = yFor(v, ticks, plotH)
                            drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }

                        // Highlight of the largest divergence
                        chart.highlightIndex?.let { i ->
                            drawRect(
                                Color(0x33FFD27A),
                                topLeft = Offset(stepPx * i, 0f),
                                size = Size(stepPx, plotH),
                            )
                            drawLine(
                                Color(0xFFFFD27A),
                                Offset(xCenter(i), 0f),
                                Offset(xCenter(i), plotH),
                                1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                            )
                        }

                        // Series
                        when (chart.kind) {
                            ChartKind.LINE -> chart.series.forEach { s ->
                                val color = seriesColor(s.colorIndex)
                                val path = Path()
                                var penDown = false
                                s.values.forEachIndexed { i, v ->
                                    if (v == null) {
                                        penDown = false
                                    } else {
                                        val p = Offset(xCenter(i), yFor(v, ticks, plotH))
                                        if (penDown) path.lineTo(p.x, p.y) else path.moveTo(p.x, p.y)
                                        penDown = true
                                        if (n <= 14) drawCircle(color, 3.dp.toPx(), p)
                                    }
                                }
                                drawPath(
                                    path,
                                    color,
                                    style = Stroke(
                                        width = 2.5.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                        pathEffect = dashFor(s.colorIndex),
                                    ),
                                )
                            }
                            ChartKind.BAR -> {
                                val groups = chart.series.size.coerceAtLeast(1)
                                val barW = stepPx * 0.8f / groups
                                val base = yFor(0.0, ticks, plotH)
                                chart.series.forEachIndexed { si, s ->
                                    val color = seriesColor(s.colorIndex)
                                    s.values.forEachIndexed { i, v ->
                                        if (v != null && v > 0.0) {
                                            val top = yFor(v, ticks, plotH)
                                            drawRect(
                                                color,
                                                topLeft = Offset(stepPx * i + stepPx * 0.1f + barW * si, top),
                                                size = Size(barW * 0.9f, base - top),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // X axis: labels spaced out so they do not overlap
                        val every = when {
                            n <= 14 -> 1
                            else -> 3
                        }
                        chart.xLabels.forEachIndexed { i, label ->
                            if (i % every == 0 || i == chart.highlightIndex) {
                                val layout = measurer.measure(label, AxisStyle)
                                drawText(
                                    layout,
                                    topLeft = Offset(xCenter(i) - layout.size.width / 2f, plotH + 4.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun stepFor(chart: ChartUi) = if (chart.xLabels.size > 14) 26.dp else 34.dp

private fun yFor(value: Double, ticks: List<Double>, plotH: Float): Float {
    val min = ticks.first()
    val max = ticks.last()
    val frac = if (max - min < 1e-9) 0.5 else (value - min) / (max - min)
    return plotH - (frac.toFloat() * plotH)
}

/** 4–6 "round" ticks covering the range. */
internal fun niceTicks(min: Double, max: Double, fromZero: Boolean): List<Double> {
    val lo = if (fromZero) 0.0 else min
    val hi = if (max - lo < 1e-9) lo + 1.0 else max
    val rawStep = (hi - lo) / 4.0
    val magnitude = 10.0.pow(floor(log10(rawStep)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * magnitude }.first { it >= rawStep }
    val start = floor(lo / step) * step
    val end = ceil(hi / step) * step
    val count = ((end - start) / step).roundToInt()
    return (0..count).map { start + it * step }
}

private fun formatTick(value: Double, unit: String): String {
    val text = if (abs(value - value.roundToInt()) < 1e-6) value.roundToInt().toString() else UnitFormatter.decimal(value, 1)
    return if (unit == "°") "$text°" else text
}
