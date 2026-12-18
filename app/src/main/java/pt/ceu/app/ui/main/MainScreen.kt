package pt.ceu.app.ui.main

import pt.ceu.app.domain.i18n.tr
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.fullLabel
import pt.ceu.app.ui.components.GlassShape
import pt.ceu.app.ui.components.SkyBackground
import pt.ceu.app.ui.theme.GlassColors
import pt.ceu.app.ui.theme.TemperatureHero
import pt.ceu.app.ui.theme.TextColors

private val HeaderHeight = 270.dp
private val ChipAreaHeight = 52.dp

@Composable
fun MainScreen(
    onOpenLocations: () -> Unit,
    onOpenMap: (Long?) -> Unit,
    onOpenCompare: (Long?) -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onLocationPermissionResult(it)
    }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.isEmpty) {
        // First use with no locations: ask for location access.
        if (state.isEmpty && !askedOnce) {
            askedOnce = true
            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    MainContent(
        state = state,
        onPageChanged = viewModel::onPageChanged,
        onRefresh = viewModel::refresh,
        onSelectModel = viewModel::selectModel,
        onRequestLocation = { permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
        onOpenLocations = onOpenLocations,
        onOpenMap = { onOpenMap(state.currentLocationId) },
        onOpenCompare = { onOpenCompare(state.currentLocationId) },
    )
}

/** Version without a ViewModel (used by UI tests and previews). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    state: MainUiState,
    onPageChanged: (Int) -> Unit = {},
    onRefresh: (Long) -> Unit = {},
    onSelectModel: (WeatherModel) -> Unit = {},
    onRequestLocation: () -> Unit = {},
    onOpenLocations: () -> Unit = {},
    onOpenMap: () -> Unit = {},
    onOpenCompare: () -> Unit = {},
) {
    val pagerState = rememberPagerState(initialPage = state.currentPage) { state.pages.size }
    var showSourceSheet by rememberSaveable { mutableStateOf(false) }

    // Pager → ViewModel
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { onPageChanged(it) }
    }
    // ViewModel → Pager (e.g. a pick in the locations list)
    LaunchedEffect(state.currentPage, state.pages.size) {
        if (state.pages.isNotEmpty() && pagerState.currentPage != state.currentPage) {
            pagerState.animateScrollToPage(state.currentPage)
        }
    }

    val sky = state.pages.getOrNull(pagerState.currentPage)?.forecast?.sky?.kind
        ?: if (state.isEmpty) SkyKind.CLEAR_DAY else SkyKind.CLOUDY_NIGHT

    Box(Modifier.fillMaxSize()) {
        SkyBackground(sky)

        when {
            state.isLoading -> Unit
            state.isEmpty -> EmptyState(onRequestLocation, onOpenLocations)
            else -> HorizontalPager(
                state = pagerState,
                key = { state.pages[it].locationId },
                modifier = Modifier.fillMaxSize(),
            ) { index ->
                LocationPage(state.pages[index], onRefresh = { onRefresh(state.pages[index].locationId) }, onSelectModel = onSelectModel)
            }
        }

        // Top bar: pages, source, map and locations (nothing overlaid at the bottom).
        if (!state.isLoading) {
            TopBar(
                state = state,
                current = pagerState.currentPage,
                onOpenSource = { showSourceSheet = true },
                onOpenMap = onOpenMap,
                onOpenLocations = onOpenLocations,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    if (showSourceSheet) {
        SourceSheet(
            state = state,
            onDismiss = { showSourceSheet = false },
            onSelect = {
                onSelectModel(it)
                showSourceSheet = false
            },
            onCompare = {
                showSourceSheet = false
                onOpenCompare()
            },
        )
    }
}

// ---------- Location page ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationPage(page: LocationPageUi, onRefresh: () -> Unit, onSelectModel: (WeatherModel) -> Unit) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val headerPx = with(density) { HeaderHeight.toPx() }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarBottomPx = with(density) { (topInset + ChipAreaHeight).toPx() }
    val compactBottomPx = with(density) { (topInset + ChipAreaHeight + 52.dp).toPx() }
    var selectedDay by rememberSaveable { mutableStateOf<Int?>(null) }

    // 0 = full header; 1 = collapsed at the top.
    val collapse by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / (headerPx * 0.7f)).coerceIn(0f, 1f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = page.isRefreshing && page.forecast != null,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topInset + ChipAreaHeight,
                    bottom = bottomInset + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    // Cards never pass over the top bar or the collapsed header.
                    .drawWithContent {
                        val top = maxOf(topBarBottomPx, compactBottomPx * collapse)
                        clipRect(top = top) { this@drawWithContent.drawContent() }
                    },
            ) {
                item(key = "header") {
                    LocationHeader(
                        page = page,
                        modifier = Modifier.graphicsLayer {
                            alpha = (1f - collapse * 1.4f).coerceIn(0f, 1f)
                            translationY = collapse * headerPx * 0.25f
                        },
                    )
                }
                val forecast = page.forecast
                if (forecast == null) {
                    item(key = "status") { PageStatus(page, onRefresh, onSelectModel) }
                } else {
                    page.error?.let { error -> item(key = "error") { ErrorBanner(error, onRefresh, onSelectModel) } }
                    item(key = "hourly") { HourlyCard(forecast.hourlySummary, forecast.hourly) }
                    if (forecast.daily.isNotEmpty()) {
                        item(key = "daily") { DailyCard(forecast.daily, onDayClick = { selectedDay = it }) }
                    }
                    item(key = "details") { DetailsGrid(forecast.details) }
                    item(key = "footer") {
                        Text(
                            "${forecast.sourceLabel}\n${forecast.updatedLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextColors.Secondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }

        CompactHeader(
            page = page,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topInset + ChipAreaHeight)
                .graphicsLayer { alpha = ((collapse - 0.55f) / 0.45f).coerceIn(0f, 1f) },
        )
    }

    val day = selectedDay?.let { page.forecast?.daily?.getOrNull(it) }
    if (day != null) {
        DayDetailSheet(day, onDismiss = { selectedDay = null })
    }
}

@Composable
private fun LocationHeader(page: LocationPageUi, modifier: Modifier = Modifier) {
    val f = page.forecast
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(top = 12.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        if (page.isDeviceLocation) {
            Text(tr("A MINHA LOCALIZAÇÃO", "MY LOCATION"), style = MaterialTheme.typography.labelSmall, color = TextColors.Primary)
        }
        Text(
            page.name,
            style = MaterialTheme.typography.headlineLarge,
            color = TextColors.Primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (f != null) {
            Text(f.header.temperature, style = TemperatureHero)
            Text(f.header.condition, style = MaterialTheme.typography.titleLarge, color = TextColors.Primary)
            Text(f.header.highLow, style = MaterialTheme.typography.titleMedium, color = TextColors.Primary)
        } else {
            Text("--°", style = TemperatureHero)
        }
    }
}

@Composable
private fun CompactHeader(page: LocationPageUi, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Text(page.name, style = MaterialTheme.typography.titleLarge, color = TextColors.Primary, maxLines = 1)
        page.forecast?.let {
            Text(it.header.compactLine, style = MaterialTheme.typography.bodyLarge, color = TextColors.Secondary)
        }
    }
}

@Composable
private fun PageStatus(page: LocationPageUi, onRetry: () -> Unit, onSelectModel: (WeatherModel) -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
        val error = page.error
        if (error == null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.semantics { contentDescription = tr("A carregar previsão", "Loading forecast") })
        } else {
            ErrorBanner(error, onRetry, onSelectModel)
        }
    }
}

@Composable
private fun ErrorBanner(error: ErrorUi, onRetry: () -> Unit, onSelectModel: (WeatherModel) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(GlassShape)
            .background(Color(0x40000000))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color(0xFFFFD27A))
            Spacer(Modifier.width(8.dp))
            Text(error.message, style = MaterialTheme.typography.bodyMedium, color = TextColors.Primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (error.canRetry) {
                TextButton(onClick = onRetry) { Text(tr("Tentar novamente", "Try again"), color = Color.White) }
            }
            error.fallback?.let { fallback ->
                TextButton(onClick = { onSelectModel(fallback) }) {
                    Text(tr("Usar ${fallback.source.displayName}", "Use ${fallback.source.displayName}"), color = Color.White)
                }
            }
        }
    }
}

// ---------- Source picker ----------

@Composable
private fun SourceChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.22f),
        modifier = Modifier
            .testTag("source_chip")
            .clip(CircleShape)
            .clickable(onClickLabel = tr("Mudar fonte de dados", "Change data source"), role = Role.Button, onClick = onClick)
            .semantics { stateDescription = label },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSheet(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSelect: (WeatherModel) -> Unit,
    onCompare: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1B2333),
        contentColor = Color.White,
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                tr("Fonte dos dados", "Data source"),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
            )
            state.sources.forEach { source ->
                Text(
                    source.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextColors.Secondary,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                )
                source.hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFD27A)) }
                source.models.forEach { model ->
                    val selected = model == state.activeModel
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = source.enabled, role = Role.RadioButton) { onSelect(model) }
                            .testTag("model_${model.source.name}_${model.id}")
                            .padding(vertical = 6.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            enabled = source.enabled,
                            colors = RadioButtonDefaults.colors(selectedColor = Color.White, unselectedColor = TextColors.Secondary),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                model.fullLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (source.enabled) Color.White else TextColors.Tertiary,
                            )
                            model.coverage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = TextColors.Tertiary)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = GlassColors.Divider, modifier = Modifier.padding(vertical = 16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onCompare)
                    .padding(vertical = 10.dp),
            ) {
                Icon(Icons.Outlined.Insights, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(tr("Comparar modelos", "Compare models"), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

// ---------- Top bar ----------

@Composable
private fun TopBar(
    state: MainUiState,
    current: Int,
    onOpenSource: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenLocations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(ChipAreaHeight)
            .padding(start = 16.dp, end = 4.dp),
    ) {
        if (state.pages.size > 1 || state.pages.any { it.isDeviceLocation }) {
            PageIndicator(state.pages, current)
            Spacer(Modifier.width(12.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            SourceChip(state.activeModelLabel, onOpenSource)
        }
        if (state.pages.isNotEmpty()) {
            IconButton(onClick = onOpenMap) {
                Icon(Icons.Outlined.Map, contentDescription = tr("Mapa de temperaturas", "Temperature map"), tint = Color.White)
            }
        }
        IconButton(onClick = onOpenLocations) {
            Icon(Icons.AutoMirrored.Filled.List, contentDescription = tr("Localizações", "Locations"), tint = Color.White)
        }
    }
}

@Composable
private fun PageIndicator(pages: List<LocationPageUi>, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = tr("Página ${current + 1} de ${pages.size}: ${pages.getOrNull(current)?.name.orEmpty()}", "Page ${current + 1} of ${pages.size}: ${pages.getOrNull(current)?.name.orEmpty()}")
        },
    ) {
        pages.forEachIndexed { i, page ->
            val color = if (i == current) Color.White else Color.White.copy(alpha = 0.4f)
            if (page.isDeviceLocation) {
                Icon(Icons.Filled.NearMe, contentDescription = null, tint = color, modifier = Modifier.size(10.dp))
            } else {
                Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            }
        }
    }
}

// ---------- No locations ----------

@Composable
private fun EmptyState(onRequestLocation: () -> Unit, onOpenLocations: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
    ) {
        Text(
            tr("Bem-vindo ao Céu", "Welcome to Céu"),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            tr("Permita o acesso à localização aproximada para ver o tempo onde está, ou pesquise uma localidade.", "Allow approximate location access to see the weather where you are, or search for a place."),
            style = MaterialTheme.typography.bodyLarge,
            color = TextColors.Primary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onRequestLocation,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B2333)),
        ) {
            Icon(Icons.Filled.NearMe, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr("Usar a minha localização", "Use my location"), fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenLocations) {
            Text(tr("Pesquisar localidade", "Search for a place"), color = Color.White, fontSize = 15.sp)
        }
    }
}
