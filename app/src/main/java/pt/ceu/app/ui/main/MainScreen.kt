package pt.ceu.app.ui.main

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.components.skyColors
import pt.ceu.app.data.prefs.PerformanceStore
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import pt.ceu.app.ui.locations.PlacesSheet
import androidx.compose.material3.IconButton
import pt.ceu.app.ui.theme.TextColors

private val PageBackground = Color(0xFF0E1117)
private val ButtonColour = Color(0xFF262B36)

@Composable
fun MainScreen(
    onOpenSettings: () -> Unit,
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

    // The places panel: null = closed, false = the list, true = straight to the search.
    var places by rememberSaveable { mutableStateOf<Boolean?>(null) }

    MainContent(
        state = state,
        onPageChanged = viewModel::onPageChanged,
        onRefresh = viewModel::refresh,
        onRequestLocation = { permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
        onOpenLocations = { places = false },
        onAddLocation = { places = true },
        onOpenSettings = onOpenSettings,
    )
    places?.let { search ->
        PlacesSheet(
            currentLocationId = state.currentLocationId,
            startWithSearch = search,
            onDismiss = { places = null },
        )
    }
}

/** Version without a ViewModel (used by UI tests and previews). */
@Composable
fun MainContent(
    state: MainUiState,
    onPageChanged: (Int) -> Unit = {},
    onRefresh: (Long) -> Unit = {},
    onRequestLocation: () -> Unit = {},
    onOpenLocations: () -> Unit = {},
    onAddLocation: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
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

    val kind = state.pages.getOrNull(pagerState.currentPage)?.forecast?.sky?.kind ?: SkyKind.CLOUDY_DAY
    Box(Modifier.fillMaxSize().skyGradient(if (state.isEmpty) SkyKind.CLEAR_DAY else kind)) {
        if (state.isEmpty) {
            EmptyState(onRequestLocation, onAddLocation)
            return@Box
        }
        if (state.isLoading) return@Box
        Column(Modifier.fillMaxSize()) {
            TopBar(
                state = state,
                current = pagerState.currentPage,
                onOpenLocations = onOpenLocations,
                onOpenSettings = onOpenSettings,
            )
            HorizontalPager(
                state = pagerState,
                key = { state.pages[it].locationId },
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { index ->
                LocationPage(state.pages[index], onRefresh = { onRefresh(state.pages[index].locationId) })
            }
        }
    }
}

/**
 * The page colour follows the weather of the place on screen: the sky's colours at the top, fading
 * into dark blue so the text stays easy to read. A plain gradient: cheap even on weak phones; the
 * colour only changes (with a short fade) when the place or the weather changes.
 */
@Composable
private fun Modifier.skyGradient(kind: SkyKind): Modifier {
    val sky = skyColors(kind)
    // Without animations the colour changes at once.
    val fade = tween<Color>(if (PerformanceStore.liteMode) 0 else 600)
    val top by animateColorAsState(sky[0], fade, label = "skyTop")
    val middle by animateColorAsState(sky[1], fade, label = "skyMiddle")
    return background(
        Brush.verticalGradient(
            0f to top,
            0.35f to lerp(middle, PageBackground, 0.35f),
            0.75f to PageBackground,
            1f to PageBackground,
        ),
    )
}

// ---------- Location page ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationPage(page: LocationPageUi, onRefresh: () -> Unit) {
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var selectedDay by rememberSaveable { mutableStateOf<Int?>(null) }
    val forecast = page.forecast

    PullToRefreshBox(
        isRefreshing = page.isRefreshing && forecast != null,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "now") {
                NowCard(page.name, page.isDeviceLocation, forecast?.header, summary = forecast?.today?.summary, warnings = forecast?.warnings.orEmpty())
            }
            if (forecast == null) {
                item(key = "status") { PageStatus(page, onRefresh) }
                return@LazyColumn
            }
            page.error?.let { error -> item(key = "error") { ErrorBanner(error, onRefresh) } }
            if (forecast.hours.isNotEmpty()) {
                item(key = "hours") { HoursCard(forecast.hours) }
            }
            if (forecast.days.isNotEmpty()) {
                item(key = "days") { DaysCard(forecast.days, onDayClick = { selectedDay = it }) }
            }
            item(key = "footer") { Footer(forecast, page.isRefreshing, onRefresh) }
        }
    }

    val day = selectedDay?.let { forecast?.days?.getOrNull(it) }
    if (day != null) {
        DayDetailSheet(day, onDismiss = { selectedDay = null })
    }
}

@Composable
private fun Footer(forecast: ForecastUi, refreshing: Boolean, onRefresh: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        Text(
            "${forecast.sourceLabel}\n${forecast.updatedLabel}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextColors.Secondary,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(
            onClick = onRefresh,
            enabled = !refreshing,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (refreshing) tr("A atualizar…", "Updating…") else tr("Atualizar agora", "Update now"),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun PageStatus(page: LocationPageUi, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
        val error = page.error
        if (error == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(tr("A carregar a previsão…", "Loading the forecast…"), style = MaterialTheme.typography.bodyLarge, color = Color.White)
            }
        } else {
            ErrorBanner(error, onRetry)
        }
    }
}

@Composable
private fun ErrorBanner(error: ErrorUi, onRetry: () -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color(0xFFFFD27A), modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(error.message, style = MaterialTheme.typography.bodyLarge, color = TextColors.Primary)
        }
        if (error.canRetry) {
            BigButton(tr("Tentar outra vez", "Try again"), Icons.Filled.Refresh, onRetry)
        }
    }
}

// ---------- Top bar ----------

@Composable
private fun TopBar(
    state: MainUiState,
    current: Int,
    onOpenLocations: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillButton(tr("Locais", "Places"), Icons.Outlined.LocationOn, onOpenLocations, Modifier.testTag("open_places"))
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(52.dp).clip(CircleShape).background(ButtonColour).testTag("open_settings"),
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = tr("Definições", "Settings"), tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        if (state.pages.size > 1) {
            Spacer(Modifier.height(10.dp))
            PageIndicator(state.pages, current, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** A button with its name written on it: no icon to guess. */
@Composable
private fun PillButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = ButtonColour, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** Dots for the places; the text says which one this is and that the others are a swipe away. */
@Composable
private fun PageIndicator(pages: List<LocationPageUi>, current: Int, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = tr(
                "Local ${current + 1} de ${pages.size}. Deslize para o lado para ver os outros.",
                "Place ${current + 1} of ${pages.size}. Swipe sideways to see the others.",
            )
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            pages.forEachIndexed { i, page ->
                val color = if (i == current) Color.White else Color.White.copy(alpha = 0.35f)
                if (page.isDeviceLocation) {
                    Icon(Icons.Filled.NearMe, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                } else {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                }
            }
        }
    }
}

// ---------- No locations ----------

@Composable
private fun BigButton(label: String, icon: ImageVector, onClick: () -> Unit, primary: Boolean = false) {
    val colours = if (primary) {
        ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B2333))
    } else {
        ButtonDefaults.buttonColors(containerColor = ButtonColour, contentColor = Color.White)
    }
    Button(
        onClick = onClick,
        colors = colours,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmptyState(onRequestLocation: () -> Unit, onSearch: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
    ) {
        Text(
            tr("Bem-vindo ao Céu", "Welcome to Céu"),
            style = MaterialTheme.typography.headlineLarge,
            color = Color.White,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(16.dp))
        Text(
            tr(
                "Para ver o tempo onde está, toque em «Usar onde estou». Também pode procurar uma terra pelo nome.",
                "To see the weather where you are, tap \"Use where I am\". You can also look a place up by name.",
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        BigButton(tr("Usar onde estou", "Use where I am"), Icons.Filled.NearMe, onRequestLocation, primary = true)
        Spacer(Modifier.height(12.dp))
        BigButton(tr("Procurar uma terra", "Look up a place"), Icons.Filled.Search, onSearch)
    }
}
