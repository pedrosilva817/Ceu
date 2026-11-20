package pt.ceu.app.ui.main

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
import pt.ceu.app.ui.components.TemperatureBar
import pt.ceu.app.ui.components.WeatherIcon
import pt.ceu.app.ui.theme.GlassColors
import pt.ceu.app.ui.theme.PrecipitationBlue
import pt.ceu.app.ui.theme.TextColors

@Composable
fun HourlyCard(summary: String, items: List<HourlyItemUi>, modifier: Modifier = Modifier) {
    GlassCard(title = "Previsão horária", icon = Icons.Outlined.Schedule, modifier = modifier) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = TextColors.Primary)
        HorizontalDivider(color = GlassColors.Divider, thickness = 0.5.dp)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(items, key = { it.contentDescription }) { item ->
                when (item) {
                    is HourlyItemUi.Hour -> HourCell(item)
                    is HourlyItemUi.SunEvent -> SunEventCell(item)
                }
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
            .clearAndSetSemantics { contentDescription = item.contentDescription },
    ) {
        Text(
            item.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (item.label == "Agora") FontWeight.SemiBold else FontWeight.Medium,
            color = TextColors.Primary,
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.height(46.dp), contentAlignment = Alignment.TopCenter) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WeatherIcon(item.condition, item.isDay, size = 28.dp)
                item.precipitationChance?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = PrecipitationBlue)
                }
            }
        }
        Text(item.temperature, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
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
        Text(item.time, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = TextColors.Primary)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.height(46.dp), contentAlignment = Alignment.TopCenter) {
            Icon(
                Icons.Outlined.WbTwilight,
                contentDescription = null,
                tint = if (item.isSunrise) androidx.compose.ui.graphics.Color(0xFFFFD27A) else androidx.compose.ui.graphics.Color(0xFFFFA36B),
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            if (item.isSunrise) "Nascer" else "Pôr do sol",
            style = MaterialTheme.typography.labelSmall,
            color = TextColors.Primary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun DailyCard(rows: List<DailyRowUi>, modifier: Modifier = Modifier) {
    GlassCard(title = "Previsão a ${rows.size} dias", icon = Icons.Outlined.CalendarMonth, modifier = modifier) {
        Column {
            rows.forEachIndexed { index, row ->
                HorizontalDivider(color = GlassColors.Divider, thickness = 0.5.dp)
                DailyRow(row, Modifier.padding(vertical = if (index == rows.lastIndex) 4.dp else 2.dp))
            }
        }
    }
}

@Composable
private fun DailyRow(row: DailyRowUi, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clearAndSetSemantics { contentDescription = row.contentDescription },
    ) {
        Text(
            row.dayLabel,
            style = MaterialTheme.typography.titleMedium,
            color = TextColors.Primary,
            modifier = Modifier.width(56.dp),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(40.dp)) {
            WeatherIcon(row.condition, isDay = true, size = 26.dp)
            row.precipitationChance?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = PrecipitationBlue)
            }
        }
        Text(
            row.min,
            style = MaterialTheme.typography.titleMedium,
            color = TextColors.Tertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp),
        )
        TemperatureBar(
            rangeStart = row.rangeStart,
            rangeEnd = row.rangeEnd,
            minC = row.minC,
            maxC = row.maxC,
            currentMarker = row.currentMarker,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        )
        Text(
            row.max,
            style = MaterialTheme.typography.titleMedium,
            color = TextColors.Primary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
    }
}
