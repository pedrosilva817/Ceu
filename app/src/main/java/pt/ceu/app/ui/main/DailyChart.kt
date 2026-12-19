package pt.ceu.app.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.ui.components.GlassCard
import pt.ceu.app.ui.components.WeatherIcon
import pt.ceu.app.ui.theme.TextColors

private val ColumnWidth = 58.dp
private val MaxColour = Color(0xFFFF8A3D)
private val MinColour = Color(0xFF5AB0FF)
private val LightBar = Color(0xFF8EC5FF)
private val HeavyBar = Color(0xFF2F8FFF)
private val StrongWind = Color(0xFFFF9A3C)

/**
 * The days side by side: high and low as two lines with the band between them, then the
 * precipitation bars, the chance of rain and the wind. Tapping a day opens it hour by hour.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyCard(rows: List<DailyRowUi>, onDayClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    val amounts = rows.any { it.precipitationMm != null }
    val gusts = rows.any { it.windIsGust }
    val first = rows.first()
    val from = rows.firstNotNullOfOrNull { it.amountSource }?.let { " · $it" }.orEmpty()
    GlassCard(title = tr("Previsão a ${rows.size} dias", "${rows.size}-day forecast"), icon = Icons.Outlined.CalendarMonth, modifier = modifier) {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Box(Modifier.width(ColumnWidth * rows.size)) {
                val today = rows.indexOfFirst { it.isToday }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clearAndSetSemantics { }
                        .drawBehind {
                            val w = size.width / rows.size
                            for (i in 1 until rows.size) {
                                drawLine(Color.White.copy(alpha = 0.06f), Offset(w * i, 0f), Offset(w * i, size.height), 1f)
                            }
                            if (today >= 0) {
                                drawRoundRect(
                                    Color.White.copy(alpha = 0.07f),
                                    topLeft = Offset(w * today + 2.dp.toPx(), 0f),
                                    size = Size(w - 4.dp.toPx(), size.height),
                                    cornerRadius = CornerRadius(12.dp.toPx()),
                                )
                            }
                        }
                        .padding(vertical = 6.dp),
                ) {
                    Row {
                        rows.forEach { row ->
                            Column(Modifier.width(ColumnWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(row.shortDay, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = TextColors.Primary, maxLines = 1)
                                Text(row.dateLabel, style = MaterialTheme.typography.labelSmall, color = TextColors.Tertiary, maxLines = 1)
                                Spacer(Modifier.height(6.dp))
                                WeatherIcon(row.condition, isDay = true, size = 30.dp)
                            }
                        }
                    }
                    TemperatureLines(rows, Modifier.fillMaxWidth().height(118.dp))
                    PrecipitationBars(rows, amounts, Modifier.fillMaxWidth().height(62.dp))
                    Spacer(Modifier.height(6.dp))
                    Row {
                        rows.forEach { row ->
                            Row(Modifier.width(ColumnWidth), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WaterDrop, contentDescription = null, tint = MinColour, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(2.dp))
                                val chance = row.chancePercent
                                Text(
                                    chance?.let { "$it%" } ?: "–",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if ((chance ?: 0) >= 50) FontWeight.Bold else FontWeight.Normal,
                                    color = if ((chance ?: 0) >= 50) TextColors.Primary else TextColors.Secondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row {
                        rows.forEach { row ->
                            Row(Modifier.width(ColumnWidth), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                val colour = if (row.windStrong) StrongWind else TextColors.Secondary
                                Icon(Icons.Outlined.Flag, contentDescription = null, tint = colour, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(row.wind ?: "–", style = MaterialTheme.typography.labelSmall, color = colour, maxLines = 1)
                            }
                        }
                    }
                }
                // One tap target per day, on top of the drawing.
                Row(Modifier.matchParentSize()) {
                    rows.forEachIndexed { i, row ->
                        Box(
                            Modifier
                                .width(ColumnWidth)
                                .fillMaxHeight()
                                .clickable(onClickLabel = tr("Ver hora a hora", "View hourly"), role = Role.Button) { onDayClick(i) }
                                .clearAndSetSemantics {
                                    contentDescription = row.contentDescription
                                    role = Role.Button
                                    onClick(label = tr("Ver hora a hora", "View hourly")) { onDayClick(i); true }
                                },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LegendItem({ LineSwatch(MaxColour) }, tr("Máxima", "High"))
            LegendItem({ LineSwatch(MinColour) }, tr("Mínima", "Low"))
            LegendItem(
                { Canvas(Modifier.size(10.dp)) { drawRoundRect(HeavyBar, cornerRadius = CornerRadius(2.dp.toPx())) } },
                if (amounts) tr("Precipitação (${first.precipitationUnit})$from", "Precipitation (${first.precipitationUnit})$from")
                else tr("Intensidade da precipitação", "Precipitation intensity"),
            )
            LegendItem({ Icon(Icons.Outlined.WaterDrop, null, tint = MinColour, modifier = Modifier.size(12.dp)) }, tr("Probabilidade de precipitação", "Chance of precipitation"))
            LegendItem(
                { Icon(Icons.Outlined.Flag, null, tint = TextColors.Secondary, modifier = Modifier.size(12.dp)) },
                if (gusts) tr("Rajada máxima (${first.windUnit})$from", "Max gust (${first.windUnit})$from")
                else tr("Vento máximo (${first.windUnit})", "Max wind (${first.windUnit})"),
            )
        }
    }
}

@Composable
private fun LegendItem(swatch: @Composable () -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        swatch()
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary)
    }
}

@Composable
private fun LineSwatch(colour: Color) {
    Canvas(Modifier.size(width = 14.dp, height = 10.dp)) {
        drawLine(colour, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx())
    }
}

/** High and low as two lines across the days, the band between them shaded. */
@Composable
private fun TemperatureLines(rows: List<DailyRowUi>, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val maxStyle = MaterialTheme.typography.labelLarge.copy(color = TextColors.Primary, fontWeight = FontWeight.SemiBold)
    val minStyle = MaterialTheme.typography.labelMedium.copy(color = TextColors.Secondary)
    Canvas(modifier) {
        val w = size.width / rows.size
        val labelH = measurer.measure("0°", maxStyle).size.height
        val top = labelH + 8.dp.toPx()
        val bottom = size.height - labelH - 8.dp.toPx()
        val lo = rows.minOf { it.minC }
        val hi = maxOf(rows.maxOf { it.maxC }, lo + 1.0)
        fun y(c: Double) = (top + (1 - (c - lo) / (hi - lo)) * (bottom - top)).toFloat()
        val maxPts = rows.mapIndexed { i, r -> Offset(w * (i + 0.5f), y(r.maxC)) }
        val minPts = rows.mapIndexed { i, r -> Offset(w * (i + 0.5f), y(r.minC)) }

        val band = Path().apply {
            moveTo(maxPts.first().x, maxPts.first().y)
            maxPts.drop(1).forEach { lineTo(it.x, it.y) }
            minPts.reversed().forEach { lineTo(it.x, it.y) }
            close()
        }
        drawPath(band, Brush.verticalGradient(listOf(MaxColour.copy(alpha = 0.28f), MinColour.copy(alpha = 0.22f)), startY = top, endY = bottom))
        for ((pts, colour) in listOf(maxPts to MaxColour, minPts to MinColour)) {
            val line = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(line, colour, style = Stroke(width = 2.dp.toPx()))
            pts.forEach {
                drawCircle(Color(0xFF101418), radius = 3.5.dp.toPx(), center = it)
                drawCircle(colour, radius = 3.5.dp.toPx(), center = it, style = Stroke(width = 1.6.dp.toPx()))
            }
        }
        rows.forEachIndexed { i, r ->
            val mx = measurer.measure(r.max, maxStyle)
            drawText(mx, topLeft = Offset(maxPts[i].x - mx.size.width / 2f, maxPts[i].y - mx.size.height - 5.dp.toPx()))
            val mn = measurer.measure(r.min, minStyle)
            drawText(mn, topLeft = Offset(minPts[i].x - mn.size.width / 2f, minPts[i].y + 5.dp.toPx()))
        }
    }
}

/** Expected amount per day; without amounts (IPMA), IPMA's weak / moderate / strong intensity. */
@Composable
private fun PrecipitationBars(rows: List<DailyRowUi>, amounts: Boolean, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.labelMedium.copy(color = TextColors.Primary, fontWeight = FontWeight.SemiBold)
    val zeroStyle = MaterialTheme.typography.labelSmall.copy(color = TextColors.Tertiary)
    val scale = maxOf(rows.maxOf { it.precipitationMm ?: 0.0 }, 5.0)
    val intensityLabels = listOf(tr("Fraca", "Light"), tr("Mod.", "Mod."), tr("Forte", "Heavy"))
    Canvas(modifier) {
        val w = size.width / rows.size
        val labelH = measurer.measure("0", valueStyle).size.height
        val base = size.height - 1.dp.toPx()
        val room = base - labelH - 4.dp.toPx()
        val barW = 22.dp.toPx()
        drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
        rows.forEachIndexed { i, r ->
            val cx = w * (i + 0.5f)
            val (fraction, label, heavy) = when {
                amounts -> {
                    val mm = r.precipitationMm ?: 0.0
                    Triple((mm / scale).toFloat(), r.precipitationAmount ?: "", mm >= 10)
                }
                r.precipitationIntensity != null -> {
                    val k = r.precipitationIntensity
                    Triple(k / 3f, intensityLabels[k - 1], k >= 3)
                }
                else -> Triple(0f, "", false)
            }
            val h = if (fraction > 0f) maxOf(fraction * room, 3.dp.toPx()) else 0f
            if (h > 0f) {
                drawRoundRect(
                    if (heavy) HeavyBar else LightBar,
                    topLeft = Offset(cx - barW / 2, base - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
            if (label.isNotEmpty()) {
                val t = measurer.measure(label, if (h > 0f) valueStyle else zeroStyle)
                drawText(t, topLeft = Offset(cx - t.size.width / 2f, base - h - t.size.height - 2.dp.toPx()))
            }
        }
    }
}
