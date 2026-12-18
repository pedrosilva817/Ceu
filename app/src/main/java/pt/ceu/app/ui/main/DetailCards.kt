package pt.ceu.app.ui.main

import pt.ceu.app.domain.i18n.tr
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import pt.ceu.app.ui.components.GlassCard
import pt.ceu.app.ui.theme.TextColors

private val BigValue = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal, color = TextColors.Primary)
private val Detail = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, color = TextColors.Primary)

/** Two-column grid of square cards. Only cards with data are included. */
@Composable
fun DetailsGrid(details: DetailsUi, modifier: Modifier = Modifier) {
    val cards = buildList<@Composable (Modifier) -> Unit> {
        details.uv?.let { add { m -> UvCard(it, m) } }
        details.sun?.let { add { m -> SunCard(it, m) } }
        details.wind?.let { add { m -> WindCard(it, m) } }
        details.precipitation?.let { add { m -> PrecipitationCard(it, m) } }
        details.feelsLike?.let { add { m -> ValueCard(tr("Sensação térmica", "Feels like"), Icons.Outlined.Thermostat, it.value, null, it.detail, m) } }
        details.humidity?.let { add { m -> ValueCard(tr("Humidade", "Humidity"), Icons.Outlined.WaterDrop, it.value, null, it.detail, m) } }
        details.visibility?.let { add { m -> ValueCard(tr("Visibilidade", "Visibility"), Icons.Outlined.Visibility, it.value, null, it.detail, m) } }
        details.pressure?.let { add { m -> PressureCard(it, m) } }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { card -> card(Modifier.weight(1f).aspectRatio(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SquareCard(
    title: String,
    icon: ImageVector,
    description: String,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        title = title,
        icon = icon,
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        content = content,
    )
}

@Composable
private fun ValueCard(title: String, icon: ImageVector, value: String, subtitle: String?, detail: String?, modifier: Modifier) {
    SquareCard(title, icon, listOfNotNull(title, value, subtitle, detail).joinToString(". "), modifier) {
        Text(value, style = BigValue)
        subtitle?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary) }
        Spacer(Modifier.weight(1f))
        detail?.let { Text(it, style = Detail) }
    }
}

@Composable
private fun UvCard(uv: UvUi, modifier: Modifier) {
    SquareCard(tr("Índice UV", "UV index"), Icons.Outlined.WbSunny, tr("Índice UV ${uv.value}, ${uv.level}. ${uv.advice}", "UV index ${uv.value}, ${uv.level}. ${uv.advice}"), modifier) {
        Text(uv.value.toString(), style = BigValue)
        Text(uv.level, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
            val h = size.height
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF6BD36B), Color(0xFFF6D35B), Color(0xFFF59A45), Color(0xFFE5533D), Color(0xFFB65FE0)),
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2),
            )
            val x = (uv.fraction * size.width).coerceIn(h, size.width - h)
            drawCircle(Color.Black.copy(alpha = 0.4f), h * 0.95f, Offset(x, h / 2))
            drawCircle(Color.White, h * 0.7f, Offset(x, h / 2))
        }
        Spacer(Modifier.weight(1f))
        Text(uv.advice, style = Detail)
    }
}

@Composable
private fun SunCard(sun: SunUi, modifier: Modifier) {
    SquareCard(
        sun.title.lowercase().replaceFirstChar { it.uppercase() },
        Icons.Outlined.WbTwilight,
        tr("${sun.title.lowercase()} às ${sun.nextTime}. ${sun.secondary}", "${sun.title.lowercase()} at ${sun.nextTime}. ${sun.secondary}"),
        modifier,
    ) {
        Text(sun.nextTime, style = BigValue)
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val horizon = size.height * 0.62f
            val amp = size.height * 0.36f
            // Sun path over the day: highest at solar noon, between sunrise and sunset.
            val noon = (sun.sunriseOfDay + sun.sunsetOfDay) / 2f
            fun y(x: Float) = horizon - amp * cos(2 * PI.toFloat() * (x - noon)).let { (it - cos(PI.toFloat() * (sun.sunsetOfDay - sun.sunriseOfDay))) / 1.4f }
            val path = Path()
            val steps = 60
            for (i in 0..steps) {
                val fx = i / steps.toFloat()
                val px = fx * size.width
                if (i == 0) path.moveTo(px, y(fx)) else path.lineTo(px, y(fx))
            }
            clipRect(bottom = horizon) { drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)) }
            clipRect(top = horizon) { drawPath(path, Color.White.copy(alpha = 0.3f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)) }
            drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
            val sx = sun.nowOfDay * size.width
            val sy = y(sun.nowOfDay)
            val up = sy <= horizon
            drawCircle(if (up) Color(0x66FFE9A8) else Color.Transparent, 9.dp.toPx(), Offset(sx, sy))
            drawCircle(if (up) Color.White else Color.White.copy(alpha = 0.5f), 4.5.dp.toPx(), Offset(sx, sy))
        }
        Text(sun.secondary, style = Detail)
    }
}

@Composable
private fun WindCard(wind: WindUi, modifier: Modifier) {
    val description = buildString {
        append(tr("Vento ${wind.speed} ${wind.unit}", "Wind ${wind.speed} ${wind.unit}"))
        wind.compass?.let { append(tr(" de $it", " from $it")) }
        wind.gust?.let { append(tr(". Rajadas até $it ${wind.unit}", ". Gusts up to $it ${wind.unit}")) }
    }
    val measurer = rememberTextMeasurer()
    val letterStyle = TextStyle(fontSize = 10.sp, color = TextColors.Secondary, fontWeight = FontWeight.Medium)
    SquareCard(tr("Vento", "Wind"), Icons.Outlined.Air, description, modifier) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f * 0.92f
                val c = center
                // Ticks
                for (i in 0 until 72) {
                    val a = Math.toRadians(i * 5.0).toFloat()
                    val major = i % 18 == 0
                    val inner = r * if (major) 0.84f else 0.9f
                    drawLine(
                        Color.White.copy(alpha = if (major) 0.8f else 0.3f),
                        Offset(c.x + inner * sin(a), c.y - inner * cos(a)),
                        Offset(c.x + r * sin(a), c.y - r * cos(a)),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                listOf("N" to 0f, "E" to 90f, "S" to 180f, "O" to 270f).forEach { (label, deg) ->
                    val a = Math.toRadians(deg.toDouble()).toFloat()
                    val layout = measurer.measure(label, letterStyle)
                    val pos = Offset(c.x + r * 0.68f * sin(a), c.y - r * 0.68f * cos(a))
                    drawText(layout, topLeft = Offset(pos.x - layout.size.width / 2f, pos.y - layout.size.height / 2f))
                }
                // Arrow: points where the wind blows to (direction of origin + 180°).
                wind.directionDeg?.let { from ->
                    rotate(from + 180f, c) {
                        drawLine(Color.White, Offset(c.x, c.y + r * 0.78f), Offset(c.x, c.y - r * 0.72f), 2.dp.toPx(), StrokeCap.Round)
                        val head = Path().apply {
                            moveTo(c.x, c.y - r * 0.86f)
                            lineTo(c.x - r * 0.1f, c.y - r * 0.66f)
                            lineTo(c.x + r * 0.1f, c.y - r * 0.66f)
                            close()
                        }
                        drawPath(head, Color.White)
                        drawCircle(Color.White, 3.dp.toPx(), Offset(c.x, c.y + r * 0.78f))
                    }
                }
                drawCircle(Color(0xFF2A3446), r * 0.36f, c)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(wind.speed, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
                Text(wind.unit, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary)
            }
        }
        wind.gust?.let { Text(tr("Rajadas: $it ${wind.unit}", "Gusts: $it ${wind.unit}"), style = Detail) }
    }
}

@Composable
private fun PrecipitationCard(p: PrecipitationUi, modifier: Modifier) {
    ValueCard(tr("Precipitação", "Precipitation"), Icons.Outlined.Umbrella, p.amount, p.period, p.detail, modifier)
}

@Composable
private fun PressureCard(p: PressureUi, modifier: Modifier) {
    val trendIcon = when (p.trend) {
        PressureTrend.RISING -> Icons.Filled.ArrowUpward
        PressureTrend.FALLING -> Icons.Filled.ArrowDownward
        PressureTrend.STEADY -> Icons.Filled.Remove
    }
    SquareCard(tr("Pressão", "Pressure"), Icons.Outlined.Speed, tr("Pressão ${p.value} ${p.unit}, ${p.trend.label}", "Pressure ${p.value} ${p.unit}, ${p.trend.label}"), modifier) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val d = size.minDimension - stroke
                val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
                val start = 135f
                val sweep = 270f
                // Arc ticks
                for (i in 0..40) {
                    val a = Math.toRadians((start + sweep * i / 40f).toDouble())
                    val r = d / 2
                    val c = center
                    drawLine(
                        Color.White.copy(alpha = 0.35f),
                        Offset(c.x + (r - stroke) * cos(a).toFloat(), c.y + (r - stroke) * sin(a).toFloat()),
                        Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                drawArc(
                    color = Color.White,
                    startAngle = start + sweep * p.fraction - 2f,
                    sweepAngle = 4f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(d, d),
                    style = Stroke(stroke * 1.4f, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(trendIcon, contentDescription = null, tint = TextColors.Primary, modifier = Modifier.size(16.dp))
                Text(p.value, style = MaterialTheme.typography.titleLarge, color = TextColors.Primary)
                Text(p.unit, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.trend.label, style = Detail)
            Spacer(Modifier.width(4.dp))
        }
    }
}
