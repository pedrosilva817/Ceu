package pt.ceu.app.ui.compare

import pt.ceu.app.domain.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.util.Agreement
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.components.GlassShape
import pt.ceu.app.ui.theme.SkyColors
import pt.ceu.app.ui.theme.TextColors

@Composable
fun ComparisonScreen(onBack: () -> Unit, viewModel: ComparisonViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ComparisonContent(
        state = state,
        onBack = onBack,
        onParameter = viewModel::setParameter,
        onRange = viewModel::setRange,
        onToggleModel = viewModel::toggleModel,
        onRetry = viewModel::retry,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComparisonContent(
    state: ComparisonUiState,
    onBack: () -> Unit,
    onParameter: (ComparisonParameter) -> Unit,
    onRange: (ComparisonRange) -> Unit,
    onToggleModel: (WeatherModel) -> Unit,
    onRetry: () -> Unit,
) {
    // Always dark, like the main screen: the chart was designed for a dark background.
    val background = SkyColors.ClearNight.first()
    Scaffold(
        containerColor = background,
        contentColor = Color.White,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(tr("Comparar modelos", "Compare models"), fontWeight = FontWeight.SemiBold)
                        if (state.locationName.isNotBlank()) {
                            Text(state.locationName, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Voltar", "Back")) }
                },
                actions = {
                    IconButton(onClick = onRetry) { Icon(Icons.Outlined.Refresh, contentDescription = tr("Atualizar", "Refresh")) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = background,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Segmented(
                options = ComparisonParameter.entries,
                selected = state.parameter,
                label = { it.label },
                onSelect = onParameter,
            )
            Segmented(
                options = ComparisonRange.entries,
                selected = state.range,
                label = { it.label },
                onSelect = onRange,
            )

            if (state.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color.White, trackColor = Color.White.copy(alpha = 0.15f))
            }

            state.agreement?.let { AgreementBanner(it) }

            state.chart?.let { chart ->
                Panel {
                    Text(
                        "${state.parameter.label} (${chart.unit})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextColors.Secondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    ComparisonChart(chart)
                    chart.highlightLabel?.let {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFFFD27A)))
                            Spacer(Modifier.width(6.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = TextColors.Primary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Legend(chart)
                }
            }

            state.message?.let { Notice(it) }
            state.errors.forEach { Notice(it, isError = true) }

            Text(
                tr("Modelos", "Models"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            val bySource = state.modelOptions.groupBy { it.model.source }
            bySource.forEach { (source, options) ->
                Text(
                    source.displayName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextColors.Secondary,
                )
                if (options.none { it.enabled }) {
                    Text(tr("Requer chave de API (Definições).", "Requires an API key (Settings)."), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFD27A))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { option -> ModelChip(option, onToggleModel) }
                }
            }

            Text(
                tr(
                    "A divergência é a diferença entre o valor mais alto e o mais baixo previsto pelos modelos em cada " +
                        "momento. Quanto maior, mais incerta é a previsão.",
                    "Divergence is the difference between the highest and the lowest value the models predict at each " +
                        "moment. The larger it is, the less certain the forecast.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = TextColors.Tertiary,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = Color.White.copy(alpha = 0.22f),
                    activeContentColor = Color.White,
                    inactiveContainerColor = Color.Transparent,
                    inactiveContentColor = TextColors.Secondary,
                    activeBorderColor = Color.White.copy(alpha = 0.3f),
                    inactiveBorderColor = Color.White.copy(alpha = 0.3f),
                ),
            ) { Text(label(option)) }
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(GlassShape)
            .background(Color.White.copy(alpha = 0.07f))
            .padding(14.dp),
    ) { content() }
}

@Composable
private fun AgreementBanner(agreement: AgreementUi) {
    val (color, icon) = when (agreement.level) {
        Agreement.AGREE -> Color(0xFF6BD36B) to Icons.Outlined.CheckCircle
        Agreement.SOME -> Color(0xFFF6D35B) to Icons.Outlined.Info
        Agreement.LARGE -> Color(0xFFE5533D) to Icons.Outlined.ErrorOutline
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassShape)
            .background(color.copy(alpha = 0.16f))
            .padding(14.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(agreement.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(agreement.detail, style = MaterialTheme.typography.bodySmall, color = TextColors.Primary)
        }
    }
}

/** Legend with colour, dash style implied by the order, and each model's min–max (also useful for screen readers). */
@Composable
private fun Legend(chart: ChartUi) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        chart.series.forEach { s ->
            val values = s.values.filterNotNull()
            val range = if (values.isEmpty()) tr("sem dados", "no data") else {
                val lo = format(values.min(), chart.unit)
                val hi = format(values.max(), chart.unit)
                tr("$lo a $hi", "$lo to $hi")
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Box(Modifier.size(width = 16.dp, height = 4.dp).clip(CircleShape).background(seriesColor(s.colorIndex)))
                Spacer(Modifier.width(8.dp))
                Text(s.label, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
                Text(range, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary)
            }
        }
    }
}

private fun format(value: Double, unit: String): String = when (unit) {
    "°" -> "${value.roundToInt()}°"
    "mm", "mm/h" -> "${UnitFormatter.decimal(value, 1)} $unit"
    else -> "${value.roundToInt()} $unit"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelChip(option: ModelOptionUi, onToggle: (WeatherModel) -> Unit) {
    val color = option.colorIndex?.let(::seriesColor)
    FilterChip(
        selected = option.selected,
        enabled = option.enabled,
        onClick = { onToggle(option.model) },
        label = { Text(option.label) },
        leadingIcon = {
            if (option.selected && color != null) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            } else if (option.selected) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = TextColors.Primary,
            selectedContainerColor = Color.White.copy(alpha = 0.18f),
            selectedLabelColor = Color.White,
            disabledLabelColor = TextColors.Tertiary,
        ),
    )
}

@Composable
private fun Notice(text: String, isError: Boolean = false) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
            contentDescription = null,
            tint = if (isError) Color(0xFFFF8A80) else TextColors.Secondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextColors.Primary)
    }
}
