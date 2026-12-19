package pt.ceu.app.ui.main

import pt.ceu.app.data.prefs.DisplayStore
import pt.ceu.app.data.prefs.HomeSection
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.components.GlassShape
import pt.ceu.app.ui.components.SkyBackground
import pt.ceu.app.ui.theme.GlassColors
import pt.ceu.app.ui.theme.TemperatureHero
import pt.ceu.app.ui.theme.TextColors

private val HeaderHeight = 290.dp
private val SkyPanelHeight = 115.dp
private val ChipAreaHeight = 52.dp

@Composable
fun MainScreen(
    onOpenLocations: () -> Unit,
    onAddLocation: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: (Long?) -> Unit,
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
        onRequestLocation = { permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
        onOpenLocations = onOpenLocations,
        onAddLocation = onAddLocation,
        onOpenSettings = onOpenSettings,
        onOpenMap = { onOpenMap(state.currentLocationId) },
    )
}

/** Version without a ViewModel (used by UI tests and previews). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    state: MainUiState,
    onPageChanged: (Int) -> Unit = {},
    onRefresh: (Long) -> Unit = {},
    onRequestLocation: () -> Unit = {},
    onOpenLocations: () -> Unit = {},
    onAddLocation: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenMap: () -> Unit = {},
) {
    val pagerState = rememberPagerState(initialPage = state.currentPage) { state.pages.size }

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

    // Black page; the animated sky lives in a panel at the top of each location.
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (state.isEmpty) SkyBackground(sky)

        when {
            state.isLoading -> Unit
            state.isEmpty -> EmptyState(onRequestLocation, onAddLocation)
            else -> HorizontalPager(
                state = pagerState,
                key = { state.pages[it].locationId },
                modifier = Modifier.fillMaxSize(),
            ) { index ->
                LocationPage(state.pages[index], onRefresh = { onRefresh(state.pages[index].locationId) })
            }
        }

        // Top bar: pages, map and locations (nothing overlaid at the bottom).
        if (!state.isLoading) {
            TopBar(
                state = state,
                current = pagerState.currentPage,
                onAddLocation = onAddLocation,
                onOpenLocations = onOpenLocations,
                onOpenMap = onOpenMap,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

// ---------- Location page ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationPage(page: LocationPageUi, onRefresh: () -> Unit) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val headerPx = with(density) { (if (DisplayStore.skyShown) HeaderHeight else HeaderHeight - SkyPanelHeight).toPx() }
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
                verticalArrangement = Arrangement.spacedBy(18.dp),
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
                    item(key = "status") { PageStatus(page, onRefresh) }
                } else {
                    page.error?.let { error -> item(key = "error") { ErrorBanner(error, onRefresh) } }
                    // In the order chosen in Settings > Manage sections, without the hidden ones.
                    DisplayStore.sections.filter { it !in DisplayStore.hiddenSections }.forEach { section ->
                        when (section) {
                            HomeSection.HOURLY -> item(key = "hourly") { HourlyCard(forecast.hourlySummary, forecast.hourly) }
                            HomeSection.DAILY -> if (forecast.daily.isNotEmpty()) {
                                item(key = "daily") { DailyCard(forecast.daily, onDayClick = { selectedDay = it }) }
                            }
                            HomeSection.RAIN_CHART -> forecast.rainChart?.let { chart -> item(key = "rain_chart") { RainChartCard(chart) } }
                            HomeSection.DETAILS -> item(key = "details") { DetailsGrid(forecast.details) }
                            HomeSection.SUN_MOON -> forecast.sunMoon?.let { s -> item(key = "sun_moon") { SunMoonCard(s) } }
                            HomeSection.AIR_QUALITY -> forecast.airQuality?.let { a -> item(key = "air") { AirQualityCard(a) } }
                            HomeSection.POLLEN -> forecast.pollen?.let { p -> item(key = "pollen") { PollenCard(p) } }
                        }
                    }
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
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { heading() },
    ) {
        if (DisplayStore.skyShown) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(SkyPanelHeight)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                SkyBackground(f?.sky?.kind ?: SkyKind.CLOUDY_NIGHT, animated = DisplayStore.skyAnimated)
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(f?.header?.temperature ?: "--°", style = HeroTemp)
            f?.header?.highLowShort?.takeIf { it.isNotEmpty() }?.let {
                Spacer(Modifier.width(12.dp))
                Text(it, style = HeroSide, modifier = Modifier.padding(bottom = 12.dp))
            }
        }
        if (f != null) {
            Text(f.header.dateLabel, style = MaterialTheme.typography.labelSmall, color = TextColors.Secondary)
            Spacer(Modifier.height(6.dp))
        }
        if (page.isDeviceLocation) {
            Text(tr("A MINHA LOCALIZAÇÃO", "MY LOCATION"), style = MaterialTheme.typography.labelSmall, color = TextColors.Tertiary)
        }
        Text(
            page.name,
            style = MaterialTheme.typography.headlineSmall,
            color = TextColors.Primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (f != null) {
            Text(f.header.condition, style = MaterialTheme.typography.bodyLarge, color = TextColors.Primary)
            Text(f.header.sourceNote, style = MaterialTheme.typography.labelSmall, color = TextColors.Tertiary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private val HeroTemp = TemperatureHero.copy(fontSize = 84.sp, lineHeight = 88.sp, fontWeight = FontWeight.ExtraLight)
private val HeroSide = TemperatureHero.copy(fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraLight)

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
private fun PageStatus(page: LocationPageUi, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
        val error = page.error
        if (error == null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.semantics { contentDescription = tr("A carregar previsão", "Loading forecast") })
        } else {
            ErrorBanner(error, onRetry)
        }
    }
}

@Composable
private fun ErrorBanner(error: ErrorUi, onRetry: () -> Unit) {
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
        if (error.canRetry) {
            TextButton(onClick = onRetry) { Text(tr("Tentar novamente", "Try again"), color = Color.White) }
        }
    }
}

// ---------- Top bar ----------

@Composable
private fun TopBar(
    state: MainUiState,
    current: Int,
    onAddLocation: () -> Unit,
    onOpenLocations: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(ChipAreaHeight)
            .padding(start = 16.dp, end = 12.dp),
    ) {
        if (state.pages.size > 1 || state.pages.any { it.isDeviceLocation }) {
            PageIndicator(state.pages, current)
            Spacer(Modifier.width(12.dp))
        }
        Spacer(Modifier.weight(1f))
        // Add a place, plus a menu for the rest; switching between places is done by swiping the pages.
        TopBarButton(Icons.Filled.Add, tr("Adicionar local", "Add place"), onAddLocation, Modifier.testTag("add_place"))
        Spacer(Modifier.width(8.dp))
        Box {
            TopBarButton(Icons.Filled.MoreVert, tr("Mais opções", "More options"), { menuOpen = true }, Modifier.testTag("main_menu"))
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                offset = DpOffset(0.dp, 8.dp),
                shape = RoundedCornerShape(22.dp),
                containerColor = Color(0xF21A2130),
                tonalElevation = 0.dp,
                shadowElevation = 16.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier.widthIn(min = 236.dp),
            ) {
                Spacer(Modifier.height(4.dp))
                if (state.pages.isNotEmpty()) {
                    MenuItem(Icons.AutoMirrored.Filled.List, tr("Gerir locais", "Manage places"), tr("Ordenar e remover", "Reorder and remove")) {
                        menuOpen = false
                        onOpenLocations()
                    }
                    MenuItem(Icons.Outlined.Map, tr("Mapa", "Map"), tr("Temperaturas dos seus locais", "Temperatures of your places")) {
                        menuOpen = false
                        onOpenMap()
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
                MenuItem(Icons.Outlined.Settings, tr("Definições", "Settings"), null) {
                    menuOpen = false
                    onOpenSettings()
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** Round, translucent button over the sky. */
@Composable
private fun TopBarButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun MenuItem(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = Color.White)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary) }
            }
        },
        leadingIcon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color.White.copy(alpha = 0.10f)),
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        },
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp)),
    )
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
