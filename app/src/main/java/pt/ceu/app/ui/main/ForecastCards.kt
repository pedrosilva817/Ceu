package pt.ceu.app.ui.main

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.WarningLevel
import pt.ceu.app.ui.components.WeatherIcon
import pt.ceu.app.ui.theme.TemperatureHero
import pt.ceu.app.ui.theme.TextColors
import pt.ceu.app.ui.theme.Zoomed

/** Dark grey box that holds each part of the main screen. */
val CardColor = Color(0xFF1C2029)
val CardShape = RoundedCornerShape(24.dp)
private val Divider = Color.White.copy(alpha = 0.10f)

/** Chance of rain: a clear light blue that reads well on the dark cards. */
val RainColour = Color(0xFF7CC4FF)
private val MinColour = Color(0xFFB4BCC8)
private val NoteColour = Color(0xFFFFB566)

private val PlaceName = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium)
private val NowTemp = TemperatureHero.copy(fontSize = 76.sp, lineHeight = 80.sp, fontWeight = FontWeight.Light)

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CardColor)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun CardHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
        modifier = Modifier.semantics { heading() },
    )
}

// ---------- Now ----------

@Composable
fun NowCard(
    name: String,
    isDeviceLocation: Boolean,
    header: HeaderUi?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    warnings: List<WarningGroupUi> = emptyList(),
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isDeviceLocation) {
                Icon(Icons.Filled.NearMe, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(name, style = PlaceName, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
        if (isDeviceLocation) {
            Text(tr("Onde está agora", "Where you are now"), style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary)
        }
        if (header == null) return@Column
        if (warnings.isNotEmpty()) {
            WarningChips(warnings, Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(header.condition, header.isDay, size = 84.dp, animated = true)
            Spacer(Modifier.width(16.dp))
            Text(header.temperature, style = NowTemp)
        }
        Text(header.conditionLabel, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        if (header.highLow.isNotEmpty()) {
            Text(header.highLow, style = MaterialTheme.typography.bodyLarge, color = TextColors.Secondary, modifier = Modifier.padding(top = 2.dp))
        }
        summary?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

// ---------- Warnings ----------

private fun warningColours(level: WarningLevel): Pair<Color, Color> = when (level) {
    WarningLevel.YELLOW -> Color(0xFFFFD54F) to Color(0xFF1A1A1A)
    WarningLevel.ORANGE -> Color(0xFFFF9838) to Color(0xFF1A1A1A)
    WarningLevel.RED -> Color(0xFFE53935) to Color.White
}

/** One small coloured label per colour ("Aviso amarelo de chuva"); a tap shows all of that colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarningChips(warnings: List<WarningGroupUi>, modifier: Modifier = Modifier) {
    if (warnings.isEmpty()) return
    var open by remember { mutableStateOf<WarningGroupUi?>(null) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        warnings.forEach { w ->
            val (background, text) = warningColours(w.level)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(background)
                    .clickable(onClickLabel = tr("Ver o aviso", "See the warning")) { open = w }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .semantics(mergeDescendants = true) { contentDescription = w.title + w.warnings.joinToString("") { ". ${it.what}: ${it.period}" } },
            ) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(w.title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = text)
            }
        }
    }
    open?.let { w ->
        AlertDialog(
            onDismissRequest = { open = null },
            icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = warningColours(w.level).first) },
            title = { Zoomed { Text(w.title, textAlign = TextAlign.Center) } },
            text = { Zoomed { WarningDetails(w) } },
            confirmButton = { Zoomed { TextButton(onClick = { open = null }) { Text("OK") } } },
        )
    }
}

/** Every warning of one colour: what (when there is more than one), until when, and IPMA's words. */
@Composable
fun WarningDetails(group: WarningGroupUi) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        group.warnings.forEach { w ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (group.warnings.size > 1) {
                    Text(w.what.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                Text(w.period, style = MaterialTheme.typography.bodyLarge)
                w.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

// ---------- Strips that scroll sideways ----------

/** Card with a title, a line saying how to use it, and a row that scrolls sideways. */
@Composable
private fun StripCard(title: String, modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(CardColor)
            .padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CardHeading(title)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun HoursCard(hours: List<HourUi>, modifier: Modifier = Modifier) {
    StripCard(
        tr("Por hora", "Hour by hour"),
        modifier,
    ) {
        items(hours.size) { i -> HourCell(hours[i]) }
    }
}

@Composable
private fun HourCell(h: HourUi) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .widthIn(min = 64.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = h.contentDescription },
    ) {
        // A new day is named above its first hour; the other cells keep the line so everything lines up.
        Text(h.dayLabel.orEmpty(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = NoteColour, maxLines = 1)
        Text(h.time, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
        WeatherIcon(h.condition, h.isDay, size = 36.dp)
        Text(h.temperature, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(chanceOnly(h.rain), style = MaterialTheme.typography.bodyMedium, color = RainColour)
        WindLine(h.windSpeed, h.windFromDeg)
    }
}

/** Wind speed with an arrow pointing where the wind blows to. */
@Composable
private fun WindLine(speed: String?, fromDeg: Float?) {
    if (speed == null) {
        Text("", style = MaterialTheme.typography.bodySmall)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (fromDeg != null) {
            Icon(
                Icons.Filled.Navigation,
                contentDescription = null,
                tint = TextColors.Secondary,
                modifier = Modifier.size(14.dp).rotate(fromDeg + 180f),
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(speed, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary)
    }
}

/** "Chuva 60%" → "60%": in the strips the blue colour already says it is rain. */
private fun chanceOnly(rain: String?): String = rain?.substringAfterLast(' ').orEmpty()

@Composable
fun DaysCard(days: List<DayUi>, onDayClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    StripCard(
        tr("Próximos dias", "Next days"),
        modifier,
    ) {
        items(days.size) { i -> DayCell(days[i], onClick = { onDayClick(i) }) }
    }
}

@Composable
private fun DayCell(day: DayUi, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .widthIn(min = 88.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (day.isToday) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.04f))
            .clickable(role = Role.Button, onClickLabel = tr("Ver as horas", "See the hours"), onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = day.contentDescription },
    ) {
        Text(day.shortName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
        Text(day.shortDate, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary, maxLines = 1)
        WeatherIcon(day.condition, isDay = true, size = 40.dp)
        Text(day.max, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(day.min, style = MaterialTheme.typography.titleMedium, color = MinColour)
        Text(chanceOnly(day.rain), style = MaterialTheme.typography.bodyMedium, color = RainColour)
        day.wind?.let {
            val colour = if (day.windStrong) NoteColour else TextColors.Secondary
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Air, contentDescription = null, tint = colour, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    // "Vento até 35 km/h" → "35 km/h"; IPMA's class words stay ("moderado").
                    it.removePrefix(tr("Vento até ", "Wind up to ")).removePrefix(tr("Vento ", "Wind ")),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (day.windStrong) FontWeight.SemiBold else FontWeight.Normal,
                    color = colour,
                )
            }
        }
        if (day.notes.isNotEmpty()) {
            Text(day.notes.joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = NoteColour, textAlign = TextAlign.Center)
        }
    }
}

// ---------- One day, hour by hour ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailSheet(day: DayUi, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1B2030),
        contentColor = Color.White,
    ) {
        Zoomed { DayDetail(day.detail, Modifier.verticalScroll(rememberScrollState())) }
    }
}

/** The sheet's content (on its own for the screenshot tests). */
@Composable
fun DayDetail(d: DayDetailUi, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(d.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.semantics { heading() })
        Text(d.summary, style = MaterialTheme.typography.bodyLarge, color = TextColors.Secondary)
        d.sun?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary) }
        if (d.hours.isEmpty()) {
            Text(
                tr("O IPMA ainda não tem a previsão hora a hora para este dia.", "IPMA has no hour-by-hour forecast for this day yet."),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp),
            ) {
                d.hours.forEachIndexed { i, h ->
                    if (i > 0) HorizontalDivider(color = Divider, thickness = 1.dp)
                    HourRow(h)
                }
            }
        }
    }
}

@Composable
private fun HourRow(h: HourUi) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = h.contentDescription },
    ) {
        Text(h.time, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.widthIn(min = 64.dp))
        WeatherIcon(h.condition, h.isDay, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Text(h.temperature, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.widthIn(min = 56.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            h.rain?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = RainColour, textAlign = TextAlign.End) }
            h.wind?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary, textAlign = TextAlign.End) }
        }
    }
}
