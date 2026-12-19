package pt.ceu.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import pt.ceu.app.ui.theme.TemperatureStops

/** Temperature scale colour (°C), interpolated between the [TemperatureStops] points. */
fun temperatureColor(celsius: Double): Color {
    val c = celsius.toFloat()
    val stops = TemperatureStops
    if (c <= stops.first().first) return stops.first().second
    if (c >= stops.last().first) return stops.last().second
    val upper = stops.indexOfFirst { it.first >= c }
    val (t0, c0) = stops[upper - 1]
    val (t1, c1) = stops[upper]
    return lerp(c0, c1, (c - t0) / (t1 - t0))
}

/**
 * 10-day forecast bar: the week's track, a coloured segment with the day's range
 * and, for today, a dot with the current temperature.
 */
@Composable
fun TemperatureBar(
    rangeStart: Float,
    rangeEnd: Float,
    minC: Double,
    maxC: Double,
    currentMarker: Float?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.height(6.dp)) {
        val h = size.height
        val radius = CornerRadius(h / 2, h / 2)
        drawRoundRect(Color.Black.copy(alpha = 0.22f), cornerRadius = radius)

        val startX = rangeStart * size.width
        val endX = (rangeEnd * size.width).coerceAtLeast(startX + h)
        val mid = (minC + maxC) / 2
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(temperatureColor(minC), temperatureColor(mid), temperatureColor(maxC)),
                startX = startX,
                endX = endX,
            ),
            topLeft = Offset(startX, 0f),
            size = Size(endX - startX, h),
            cornerRadius = radius,
        )

        currentMarker?.let { m ->
            val center = Offset((m * size.width).coerceIn(h / 2, size.width - h / 2), h / 2)
            drawCircle(Color.Black.copy(alpha = 0.45f), radius = h * 0.95f, center = center)
            drawCircle(Color.White, radius = h * 0.65f, center = center)
        }
    }
}

/**
 * Daily column bar: the week's range from bottom (coldest) to top (warmest), the day's range in
 * colour and, for today, a dot with the current temperature.
 */
@Composable
fun VerticalTemperatureBar(
    rangeStart: Float,
    rangeEnd: Float,
    minC: Double,
    maxC: Double,
    currentMarker: Float?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val radius = CornerRadius(w / 2, w / 2)
        drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = radius)
        val bottomY = size.height - rangeStart * size.height
        val topY = (size.height - rangeEnd * size.height).coerceAtMost(bottomY - w)
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(temperatureColor(maxC), temperatureColor((minC + maxC) / 2), temperatureColor(minC)),
                startY = topY,
                endY = bottomY,
            ),
            topLeft = Offset(0f, topY),
            size = Size(w, bottomY - topY),
            cornerRadius = radius,
        )
        currentMarker?.let { m ->
            val center = Offset(w / 2, (size.height - m * size.height).coerceIn(w / 2, size.height - w / 2))
            drawCircle(Color.Black.copy(alpha = 0.45f), radius = w * 0.8f, center = center)
            drawCircle(Color.White, radius = w * 0.55f, center = center)
        }
    }
}
