package pt.ceu.app.ui.main

import pt.ceu.app.ui.components.temperatureColor
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.Canvas
import pt.ceu.app.domain.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pt.ceu.app.ui.components.GlassCard
import pt.ceu.app.ui.components.WeatherIcon
import pt.ceu.app.ui.theme.GlassColors
import pt.ceu.app.ui.theme.PrecipitationBlue
import pt.ceu.app.ui.theme.TextColors

@Composable
fun HourlyCard(summary: String, items: List<HourlyItemUi>, modifier: Modifier = Modifier) {
    GlassCard(title = tr("Previsão horária", "Hourly forecast"), icon = Icons.Outlined.Schedule, modifier = modifier) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = TextColors.Primary)
        HorizontalDivider(color = GlassColors.Divider, thickness = 0.5.dp)
        HourlyRow(items)
    }
}

@Composable
fun HourlyRow(items: List<HourlyItemUi>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items(items, key = { it.contentDescription }) { item ->
            when (item) {
                is HourlyItemUi.Hour -> HourCell(item)
                is HourlyItemUi.SunEvent -> SunEventCell(item)
            }
        }
    }
}

/** Sheet with the hour-by-hour forecast of the day picked in the 10-day forecast. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailSheet(row: DailyRowUi, onDismiss: () -> Unit) {
    val d = row.detail
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1B2333),
        contentColor = Color.White,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(row.condition, isDay = true, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        d.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(d.summary, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary)
                }
            }
            if (d.hours.isEmpty()) {
                Text(
                    tr("Esta fonte não tem previsão hora a hora para este dia.", "This source has no hourly forecast for this day."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextColors.Secondary,
                )
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                ) { HourlyRow(d.hours) }
            }
            d.facts.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary, modifier = Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = TextAlign.End)
                }
                HorizontalDivider(color = GlassColors.Divider, thickness = 0.5.dp)
            }
        }
    }
}

@Composable
private fun HourCell(item: HourlyItemUi.Hour) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (item.label == tr("Agora", "Now")) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .padding(vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = item.contentDescription },
    ) {
        Text(item.temperature, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
        Text(
            item.precipitationChance ?: " ",
            style = MaterialTheme.typography.labelSmall,
            color = PrecipitationBlue,
        )
        Spacer(Modifier.height(4.dp))
        WeatherIcon(item.condition, item.isDay, size = 28.dp)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.height(30.dp), contentAlignment = Alignment.TopCenter) {
            if (item.windSpeed != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(item.windSpeed, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary)
                    item.windDirectionDeg?.let { from ->
                        // The arrow points where the wind blows to.
                        Icon(
                            Icons.Filled.Navigation,
                            contentDescription = null,
                            tint = TextColors.Secondary,
                            modifier = Modifier.size(12.dp).rotate(from + 180f),
                        )
                    }
                }
            }
        }
        Text(
            item.label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (item.label == tr("Agora", "Now")) FontWeight.SemiBold else FontWeight.Normal,
            color = TextColors.Primary,
        )
    }
}

@Composable
private fun SunEventCell(item: HourlyItemUi.SunEvent) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(58.dp)
            .clearAndSetSemantics { contentDescription = item.contentDescription },
    ) {
        Text(item.time, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.height(64.dp), contentAlignment = Alignment.TopCenter) {
            Icon(
                Icons.Outlined.WbTwilight,
                contentDescription = null,
                tint = if (item.isSunrise) androidx.compose.ui.graphics.Color(0xFFFFD27A) else androidx.compose.ui.graphics.Color(0xFFFFA36B),
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            if (item.isSunrise) tr("Nascer", "Sunrise") else tr("Pôr do sol", "Sunset"),
            style = MaterialTheme.typography.labelSmall,
            color = TextColors.Primary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun DailyCard(rows: List<DailyRowUi>, onDayClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    GlassCard(title = tr("Previsão a ${rows.size} dias", "${rows.size}-day forecast"), icon = Icons.Outlined.CalendarMonth, modifier = modifier) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            itemsIndexed(rows, key = { _, row -> row.dayLabel + row.contentDescription }) { index, row ->
                DayColumn(row, onSelect = { onDayClick(index) })
            }
        }
        Text(
            tr("Toque num dia para ver hora a hora.", "Tap a day to see it hour by hour."),
            style = MaterialTheme.typography.labelSmall,
            color = TextColors.Tertiary,
        )
    }
}

/** One day: the bar sits at its real height on the week's scale, high above, low below. */
@Composable
private fun DayColumn(row: DailyRowUi, onSelect: () -> Unit) {
    val measurer = rememberTextMeasurer()
    val maxStyle = MaterialTheme.typography.titleSmall.copy(color = TextColors.Primary)
    val minStyle = MaterialTheme.typography.titleSmall.copy(color = TextColors.Secondary)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = tr("Ver hora a hora", "View hourly"), role = Role.Button, onClick = onSelect)
            .clearAndSetSemantics {
                contentDescription = row.contentDescription
                role = Role.Button
                onClick(label = tr("Ver hora a hora", "View hourly")) { onSelect(); true }
            }
            .padding(vertical = 6.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val maxText = measurer.measure(row.max, maxStyle)
            val minText = measurer.measure(row.min, minStyle)
            val top = maxText.size.height + 4.dp.toPx()
            val bottom = size.height - minText.size.height - 4.dp.toPx()
            val span = bottom - top
            val barW = 6.dp.toPx()
            val y1 = bottom - row.rangeEnd * span
            val y0 = maxOf(bottom - row.rangeStart * span, y1 + barW)
            val x = size.width / 2
            drawRoundRect(
                Brush.verticalGradient(listOf(temperatureColor(row.maxC), temperatureColor(row.minC)), startY = y1, endY = y0),
                topLeft = Offset(x - barW / 2, y1),
                size = Size(barW, y0 - y1),
                cornerRadius = CornerRadius(barW / 2),
            )
            row.currentMarker?.let { m ->
                val cy = (bottom - m * span).coerceIn(y1, y0)
                drawCircle(Color.Black.copy(alpha = 0.45f), barW * 0.95f, Offset(x, cy))
                drawCircle(Color.White, barW * 0.7f, Offset(x, cy))
            }
            drawText(maxText, topLeft = Offset(x - maxText.size.width / 2f, y1 - maxText.size.height - 3.dp.toPx()))
            drawText(minText, topLeft = Offset(x - minText.size.width / 2f, y0 + 3.dp.toPx()))
        }
        Spacer(Modifier.height(6.dp))
        Text(row.precipitationChance ?: " ", style = MaterialTheme.typography.labelSmall, color = PrecipitationBlue)
        Spacer(Modifier.height(4.dp))
        WeatherIcon(row.condition, isDay = true, size = 28.dp)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.height(30.dp), contentAlignment = Alignment.TopCenter) {
            if (row.windSpeed != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(row.windSpeed, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary)
                    row.windDirectionDeg?.let { from ->
                        Icon(Icons.Filled.Navigation, contentDescription = null, tint = TextColors.Secondary, modifier = Modifier.size(12.dp).rotate(from + 180f))
                    }
                }
            }
        }
        Text(row.dayLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = TextColors.Primary)
    }
}
