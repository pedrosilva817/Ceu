package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.AqiScale
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.ui.components.GlassCard
import pt.ceu.app.ui.theme.PrecipitationBlue
import pt.ceu.app.ui.theme.TextColors

private val AxisLabel = TextStyle(fontSize = 11.sp, color = TextColors.Tertiary)
private val ChartBlue = Color(0xFF2F9BFF)

/** Area chart of the chance of precipitation over the next 24 hours. */
@Composable
fun RainChartCard(chart: RainChartUi, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    GlassCard(
        title = tr("Probabilidade de precipitação", "Chance of precipitation"),
        icon = Icons.Outlined.Umbrella,
        modifier = modifier.clearAndSetSemantics { contentDescription = chart.contentDescription },
    ) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val left = 34.dp.toPx()
            val bottom = size.height - 18.dp.toPx()
            val top = 6.dp.toPx()
            val w = size.width - left
            val h = bottom - top
            // Grid at 0, 50 and 100 %.
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = bottom - f * h
                drawLine(Color.White.copy(alpha = 0.10f), Offset(left, y), Offset(size.width, y), 1.dp.toPx())
                val layout = measurer.measure("${(f * 100).toInt()}%", AxisLabel)
                drawText(layout, topLeft = Offset(0f, y - layout.size.height / 2f))
            }
            val n = chart.values.size
            fun x(i: Int) = left + w * i / (n - 1).coerceAtLeast(1)
            fun y(v: Float) = bottom - v.coerceIn(0f, 1f) * h
            val line = Path()
            chart.values.forEachIndexed { i, v ->
                if (i == 0) line.moveTo(x(i), y(v)) else {
                    // Smooth curve through the hours.
                    val px = x(i - 1)
                    val mid = (px + x(i)) / 2
                    line.cubicTo(mid, y(chart.values[i - 1]), mid, y(v), x(i), y(v))
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(x(n - 1), bottom)
                lineTo(x(0), bottom)
                close()
            }
            drawPath(area, ChartBlue)
            drawPath(line, ChartBlue, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
            chart.labels.forEach { (i, label) ->
                val layout = measurer.measure(label, AxisLabel)
                val lx = (x(i) - layout.size.width / 2f).coerceIn(left, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(lx, bottom + 4.dp.toPx()))
            }
        }
    }
}

/** Sun arc from sunrise to sunset, and the moon's phase. */
@Composable
fun SunMoonCard(s: SunMoonUi, modifier: Modifier = Modifier) {
    GlassCard(
        title = tr("Sol e lua", "Sun and moon"),
        icon = Icons.Outlined.NightsStay,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = tr(
                "Nascer do sol às ${s.sunrise}, pôr do sol às ${s.sunset}, ${s.dayLength}. Lua: ${s.moonName}, ${s.moonIllumination} iluminada. Próxima lua cheia a ${s.nextFullMoon}, próxima lua nova a ${s.nextNewMoon}.",
                "Sunrise at ${s.sunrise}, sunset at ${s.sunset}, ${s.dayLength}. Moon: ${s.moonName}, ${s.moonIllumination} lit. Next full moon ${s.nextFullMoon}, next new moon ${s.nextNewMoon}.",
            )
        },
    ) {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val baseY = size.height - 6.dp.toPx()
            val r = minOf(size.width * 0.38f, size.height - 14.dp.toPx())
            val c = Offset(size.width / 2, baseY)
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())
            drawArc(
                Color(0xFFFFD27A).copy(alpha = 0.7f), 180f, 180f, false,
                topLeft = Offset(c.x - r, c.y - r), size = Size(2 * r, 2 * r),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
            )
            listOf(-1f, 1f).forEach { side -> drawCircle(Color(0xFFFFB25A), 5.dp.toPx(), Offset(c.x + side * r, baseY)) }
            s.sunProgress?.let { p ->
                val a = PI * (1 - p)
                val sun = Offset(c.x + r * cos(a).toFloat(), c.y - r * sin(a).toFloat())
                drawCircle(Color(0x55FFE9A8), 13.dp.toPx(), sun)
                drawCircle(Color(0xFFFFD27A), 8.dp.toPx(), sun)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(s.sunrise, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
            Text(s.dayLength, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).align(Alignment.CenterVertically))
            Text(s.sunset, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            MoonItem(s.moonCycle, tr("Hoje", "Today"), "${s.moonName} · ${s.moonIllumination}")
            MoonItem(0.5f, s.nextFullMoon, tr("Lua cheia", "Full moon"))
            MoonItem(0f, s.nextNewMoon, tr("Lua nova", "New moon"))
        }
    }
}

@Composable
private fun MoonItem(cycle: Float, title: String, subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(104.dp)) {
        Canvas(Modifier.size(40.dp)) { drawMoon(cycle) }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TextColors.Primary)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary, textAlign = TextAlign.Center)
    }
}

/** Moon disc lit for a point in the cycle (0 new, 0.5 full), as seen from the northern hemisphere. */
private fun DrawScope.drawMoon(cycle: Float) {
    val r = size.minDimension / 2 * 0.92f
    val c = center
    drawCircle(Color(0xFF2B3140), r, c)
    drawCircle(Color.White.copy(alpha = 0.35f), r, c, style = Stroke(1.dp.toPx()))
    val k = cos(2 * PI * cycle).toFloat()
    val waxing = cycle < 0.5f
    val steps = 48
    val lit = Path()
    // Down the limb, back up the terminator.
    for (i in 0..steps) {
        val y = -r + 2 * r * i / steps
        val half = sqrt((r * r - y * y).coerceAtLeast(0f))
        val x = if (waxing) half else -half
        if (i == 0) lit.moveTo(c.x + x, c.y + y) else lit.lineTo(c.x + x, c.y + y)
    }
    for (i in steps downTo 0) {
        val y = -r + 2 * r * i / steps
        val half = sqrt((r * r - y * y).coerceAtLeast(0f))
        val x = if (waxing) half * k else -half * k
        lit.lineTo(c.x + x, c.y + y)
    }
    lit.close()
    drawPath(lit, Color(0xFFF4EBC8))
}

private fun aqiColor(aqi: Int, scale: AqiScale): Color =
    if (scale == AqiScale.US) usAqiColor(aqi) else aqiColor(aqi)

/** EPA colours for the US Air Quality Index. */
private fun usAqiColor(aqi: Int): Color = when {
    aqi <= 50 -> Color(0xFF00E400)
    aqi <= 100 -> Color(0xFFFFFF00)
    aqi <= 150 -> Color(0xFFFF7E00)
    aqi <= 200 -> Color(0xFFFF0000)
    aqi <= 300 -> Color(0xFF8F3F97)
    else -> Color(0xFF7E0023)
}

/** EEA colours for the European Air Quality Index. */
private fun aqiColor(aqi: Int): Color = when {
    aqi <= 20 -> Color(0xFF50F0E6)
    aqi <= 40 -> Color(0xFF50CCAA)
    aqi <= 60 -> Color(0xFFF0E641)
    aqi <= 80 -> Color(0xFFFF5050)
    aqi <= 100 -> Color(0xFF960032)
    else -> Color(0xFF7D2181)
}

@Composable
fun AirQualityCard(a: AirQualityUi, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    GlassCard(
        title = tr("Qualidade do ar", "Air quality"),
        icon = Icons.Outlined.Air,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = tr("Qualidade do ar ${a.aqi}, ${a.level}. ${a.advice}", "Air quality ${a.aqi}, ${a.level}. ${a.advice}")
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.aqi.toString(), style = TextStyle(fontSize = 40.sp, lineHeight = 44.sp), color = aqiColor(a.aqi, a.scale))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(a.level, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
                Text(a.advice, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary)
            }
        }
        if (a.bars.size >= 2) {
            val max = (a.bars.max().coerceAtLeast(if (a.scale == AqiScale.US) 100 else 40)).toFloat()
            Canvas(Modifier.fillMaxWidth().height(86.dp)) {
                val bottom = size.height - 16.dp.toPx()
                val gap = 2.dp.toPx()
                val bw = (size.width - gap * (a.bars.size - 1)) / a.bars.size
                a.bars.forEachIndexed { i, v ->
                    val bh = (v / max) * bottom
                    drawRoundRect(aqiColor(v, a.scale), Offset(i * (bw + gap), bottom - bh), Size(bw, bh), CornerRadius(2.dp.toPx()))
                }
                a.barLabels.forEach { (i, label) ->
                    val layout = measurer.measure(label, AxisLabel)
                    val lx = (i * (bw + gap)).coerceAtMost(size.width - layout.size.width)
                    drawText(layout, topLeft = Offset(lx, bottom + 3.dp.toPx()))
                }
            }
        }
        // Scale 0–100 with the current position.
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val h = size.height
            drawRoundRect(
                Brush.horizontalGradient(
                    if (a.scale == AqiScale.US) listOf(25, 75, 125, 175, 250, 350).map(::usAqiColor)
                    else listOf(10, 30, 50, 70, 90, 110).map(::aqiColor),
                ),
                cornerRadius = CornerRadius(h / 2),
            )
            val x = (a.fraction * size.width).coerceIn(h, size.width - h)
            drawCircle(Color.Black.copy(alpha = 0.4f), h * 0.95f, Offset(x, h / 2))
            drawCircle(Color.White, h * 0.7f, Offset(x, h / 2))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(tr("Bom", "Good"), style = AxisLabel, modifier = Modifier.weight(1f))
            Text(if (a.scale == AqiScale.US) tr("Perigoso", "Hazardous") else tr("Extremamente fraco", "Extremely poor"), style = AxisLabel)
        }
        a.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary) }
        Text(
            (if (a.scale == AqiScale.US) tr("Índice dos EUA (EPA)", "US index (EPA)") else tr("Índice europeu (EEA)", "European index (EEA)")) +
                " · Copernicus CAMS · Open-Meteo",
            style = AxisLabel,
        )
    }
}

@Composable
fun PollenCard(p: PollenUi, modifier: Modifier = Modifier) {
    GlassCard(
        title = tr("Pólen (próximas 24 h)", "Pollen (next 24 h)"),
        icon = Icons.Outlined.LocalFlorist,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = tr("Pólen: ", "Pollen: ") + p.items.joinToString(", ") { "${it.name} ${it.level}" }
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            p.items.forEachIndexed { i, item ->
                val icon: ImageVector = when (i) {
                    0 -> Icons.Outlined.Park
                    1 -> Icons.Outlined.Grass
                    else -> Icons.Outlined.LocalFlorist
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
                    Text(item.name, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary)
                    Spacer(Modifier.height(6.dp))
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
                        Canvas(Modifier.size(56.dp)) {
                            val stroke = 4.dp.toPx()
                            drawArc(Color.White.copy(alpha = 0.15f), 135f, 270f, false, topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                            if (item.index > 0) {
                                drawArc(pollenColor(item.index), 135f, 270f * item.index / 4f, false, topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                        }
                        Icon(icon, contentDescription = null, tint = TextColors.Primary, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(item.level, style = MaterialTheme.typography.titleSmall, color = TextColors.Primary)
                }
            }
        }
    }
}

private fun pollenColor(index: Int): Color = when (index) {
    1 -> Color(0xFF6BD36B)
    2 -> Color(0xFFF6D35B)
    3 -> Color(0xFFF59A45)
    else -> Color(0xFFE5533D)
}
