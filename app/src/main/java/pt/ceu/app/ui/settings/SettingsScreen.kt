package pt.ceu.app.ui.settings

import android.Manifest
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ceu.app.BuildConfig
import pt.ceu.app.MainActivity
import pt.ceu.app.data.prefs.DisplayStore
import pt.ceu.app.data.prefs.HomeSection
import pt.ceu.app.data.prefs.IconSet
import pt.ceu.app.data.prefs.LanguageStore
import pt.ceu.app.data.prefs.PerformanceStore
import pt.ceu.app.data.sync.ForecastSyncWorker
import pt.ceu.app.data.update.AppUpdater
import pt.ceu.app.domain.i18n.AppLanguage
import pt.ceu.app.domain.i18n.I18n
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.AqiScale
import pt.ceu.app.domain.model.DistanceUnit
import pt.ceu.app.domain.model.ModelCatalog
import pt.ceu.app.domain.model.PrecipitationDisplay
import pt.ceu.app.domain.model.PrecipitationUnit
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.components.SkyBackground
import pt.ceu.app.ui.components.WeatherIcon

/** The pages of Settings; the main list opens the others. */
enum class SettingsPage { MAIN, SKY, NOTIFICATIONS, UNITS, PROVIDERS, SOURCE, ICONS, SECTIONS, TROUBLESHOOTING, PRIVACY, ABOUT }

private const val REPO_URL = "https://github.com/pedrosilva817/Ceu"
private const val FEEDBACK_URL = "$REPO_URL/issues/new"

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    BackHandler(enabled = page != SettingsPage.MAIN) {
        page = if (page == SettingsPage.SOURCE) SettingsPage.PROVIDERS else SettingsPage.MAIN
    }
    SettingsContent(
        page = page,
        state = state,
        updateState = updateState,
        actions = viewModel,
        onOpen = { page = it },
        onBack = {
            when (page) {
                SettingsPage.MAIN -> onBack()
                SettingsPage.SOURCE -> page = SettingsPage.PROVIDERS
                else -> page = SettingsPage.MAIN
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    page: SettingsPage,
    state: SettingsUiState,
    updateState: UpdateUi,
    actions: SettingsActions,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        containerColor = Color.Black,
        contentColor = Color.White,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black, scrolledContainerColor = Color.Black, titleContentColor = Color.White, navigationIconContentColor = Color.White),
                title = { Text(pageTitle(page), fontWeight = FontWeight.Normal) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Voltar", "Back")) }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when (page) {
                SettingsPage.MAIN -> mainPage(state, actions, onOpen)
                SettingsPage.SKY -> item { SkyPage() }
                SettingsPage.NOTIFICATIONS -> item { NotificationsPage(state, actions) }
                SettingsPage.UNITS -> item { UnitsPage(state, actions) }
                SettingsPage.PROVIDERS -> item { ProvidersPage(onOpen) }
                SettingsPage.SOURCE -> sourcePage(state, actions)
                SettingsPage.ICONS -> item { IconsPage() }
                SettingsPage.SECTIONS -> sectionsPage()
                SettingsPage.TROUBLESHOOTING -> item { TroubleshootingPage() }
                SettingsPage.PRIVACY -> item { PrivacyPage() }
                SettingsPage.ABOUT -> aboutPage(state, updateState, actions)
            }
        }
    }
}

private fun pageTitle(page: SettingsPage): String = when (page) {
    SettingsPage.MAIN -> tr("Definições", "Settings")
    SettingsPage.SKY -> tr("Imagem do céu", "Sky image")
    SettingsPage.NOTIFICATIONS -> tr("Notificações", "Notifications")
    SettingsPage.UNITS -> tr("Unidades e formatos", "Units and formats")
    SettingsPage.PROVIDERS -> tr("Fornecedores de dados", "Data providers")
    SettingsPage.SOURCE -> tr("Fonte da previsão", "Forecast source")
    SettingsPage.ICONS -> tr("Conjunto de ícones", "Icon set")
    SettingsPage.SECTIONS -> tr("Gerir secções", "Manage sections")
    SettingsPage.TROUBLESHOOTING -> tr("Resolução de problemas", "Troubleshooting")
    SettingsPage.PRIVACY -> tr("Dados pessoais", "Personal data")
    SettingsPage.ABOUT -> tr("Acerca do Céu", "About Céu")
}

// ---------------------------------------------------------------- Main list

private fun LazyListScope.mainPage(state: SettingsUiState, actions: SettingsActions, onOpen: (SettingsPage) -> Unit) {
    item {
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        val prefs = state.preferences
        var dialog by remember { mutableStateOf<String?>(null) }
        Column {
            NavRow(tr("Imagem do céu", "Sky image"), skySummary()) { onOpen(SettingsPage.SKY) }
            NavRow(
                tr("Notificações", "Notifications"),
                if (prefs.rainAlertsEnabled) tr("Avisos de chuva ligados", "Rain alerts on") else tr("Avisos de chuva desligados", "Rain alerts off"),
            ) { onOpen(SettingsPage.NOTIFICATIONS) }
            NavRow(tr("Unidades e formatos", "Units and formats"), unitsSummary(state)) { onOpen(SettingsPage.UNITS) }
            NavRow(
                tr("Fornecedores de dados", "Data providers"),
                tr("Previsão: ${ModelCatalog.name(DisplayStore.forecastModel.value ?: ModelCatalog.IPMA)} · qualidade do ar: Copernicus", "Forecast: ${ModelCatalog.name(DisplayStore.forecastModel.value ?: ModelCatalog.IPMA)} · air quality: Copernicus"),
            ) { onOpen(SettingsPage.PROVIDERS) }
            NavRow(tr("Tema", "Theme"), themeLabel(prefs.theme)) { dialog = "theme" }
            NavRow(tr("Conjunto de ícones", "Icon set"), iconSetLabel(DisplayStore.iconSet)) { onOpen(SettingsPage.ICONS) }
            NavRow(tr("Gerir secções", "Manage sections"), tr("Esconder e ordenar o que aparece no ecrã principal", "Hide and reorder what the main screen shows")) { onOpen(SettingsPage.SECTIONS) }
            NavRow(tr("Frequência de atualização", "Refresh interval"), refreshLabel(DisplayStore.refreshMinutes)) { dialog = "refresh" }
            NavRow(tr("Idioma", "Language"), I18n.language.nativeName) { dialog = "language" }
            NavRow(tr("Resolução de problemas", "Troubleshooting"), tr("Widget, localização, avisos que não chegam e modo leve", "Widget, location, missing alerts and lite mode")) { onOpen(SettingsPage.TROUBLESHOOTING) }
            NavRow(tr("Feedback", "Feedback"), tr("Comunique erros e sugestões no GitHub", "Report bugs and ideas on GitHub")) { uriHandler.openUri(FEEDBACK_URL) }
            NavRow(tr("Dados pessoais", "Personal data"), tr("O que fica guardado e como apagar", "What is stored and how to delete it")) { onOpen(SettingsPage.PRIVACY) }
            NavRow(tr("Acerca do Céu", "About Céu"), tr("Versão ${BuildConfig.VERSION_NAME}, atualizações e atribuições", "Version ${BuildConfig.VERSION_NAME}, updates and attributions"), divider = false) { onOpen(SettingsPage.ABOUT) }
        }
        when (dialog) {
            "theme" -> ChoiceDialog(
                title = tr("Tema", "Theme"),
                options = ThemePreference.entries,
                selected = prefs.theme,
                label = ::themeLabel,
                onDismiss = { dialog = null },
                onSelect = actions::setTheme,
            )
            "refresh" -> ChoiceDialog(
                title = tr("Frequência de atualização", "Refresh interval"),
                options = DisplayStore.RefreshChoices,
                selected = DisplayStore.refreshMinutes,
                label = ::refreshLabel,
                note = tr(
                    "Com que frequência as previsões, o widget e os avisos se atualizam em segundo plano. O Android pode atrasar um pouco para poupar bateria.",
                    "How often forecasts, the widget and alerts refresh in the background. Android may delay it a little to save battery.",
                ),
                onDismiss = { dialog = null },
                onSelect = {
                    DisplayStore.setRefreshMinutes(context, it)
                    ForecastSyncWorker.schedule(context)
                },
            )
            "language" -> ChoiceDialog(
                title = tr("Idioma", "Language"),
                options = AppLanguage.entries,
                selected = I18n.language,
                label = { it.nativeName },
                onDismiss = { dialog = null },
                onSelect = { language ->
                    if (language != I18n.language) {
                        LanguageStore.save(context, language)
                        I18n.language = language
                        // Restart the UI so every screen and view model rebuilds its text.
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                        )
                    }
                },
            )
        }
    }
}

private fun skySummary(): String = when {
    !DisplayStore.skyShown -> tr("Escondida", "Hidden")
    !DisplayStore.skyAnimated || PerformanceStore.liteMode -> tr("Parada", "Still")
    else -> tr("Animada", "Animated")
}

private fun unitsSummary(state: SettingsUiState): String {
    val p = state.preferences
    val fmt = UnitFormatter.from(p)
    return listOf(
        if (p.use24h) "24 h" else "12 h",
        if (p.temperatureUnit == TemperatureUnit.CELSIUS) "°C" else "°F",
        fmt.windUnitLabel,
        if (p.precipitationUnit == PrecipitationUnit.MM) "mm" else "in",
        if (p.distanceUnit == DistanceUnit.KM) "km" else "mi",
    ).joinToString(" · ")
}

private fun themeLabel(t: ThemePreference) = when (t) {
    ThemePreference.SYSTEM -> tr("Sistema", "System")
    ThemePreference.LIGHT -> tr("Claro", "Light")
    ThemePreference.DARK -> tr("Escuro", "Dark")
}

private fun refreshLabel(minutes: Int) = when {
    minutes < 60 -> "$minutes ${tr("minutos", "minutes")}"
    minutes == 60 -> tr("1 hora", "1 hour")
    else -> "${minutes / 60} ${tr("horas", "hours")}"
}

private fun iconSetLabel(set: IconSet) = when (set) {
    IconSet.LINE_COLOUR -> tr("Linhas a cores", "Colour lines")
    IconSet.LINE_WHITE -> tr("Linhas brancas", "White lines")
    IconSet.FILLED -> tr("Preenchidos", "Filled")
}

// ---------------------------------------------------------------- Sky image

@Composable
private fun SkyPage() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(115.dp)
                .clip(RoundedCornerShape(18.dp)),
        ) {
            if (DisplayStore.skyShown) SkyBackground(SkyKind.PARTLY_CLOUDY_DAY, animated = DisplayStore.skyAnimated)
        }
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            tr("Mostrar a imagem do céu", "Show the sky image"),
            tr("O painel no topo do ecrã principal, com o céu da previsão atual.", "The panel at the top of the main screen, with the current forecast's sky."),
            DisplayStore.skyShown,
        ) { DisplayStore.setSky(context, it, DisplayStore.skyAnimated) }
        SwitchRow(
            tr("Animação", "Animation"),
            if (PerformanceStore.liteMode) tr("Desligada pelo modo leve (Resolução de problemas).", "Turned off by lite mode (Troubleshooting).")
            else tr("Nuvens a passar, chuva, neve, relâmpagos e estrelas para todas as previsões.", "Drifting clouds, rain, snow, lightning and stars for every forecast."),
            DisplayStore.skyAnimated && !PerformanceStore.liteMode,
            enabled = DisplayStore.skyShown && !PerformanceStore.liteMode,
        ) { DisplayStore.setSky(context, DisplayStore.skyShown, it) }
        Note(tr("As nuvens são desenhadas pelo próprio Céu no telemóvel: não há fotografias nem dados extra a transferir.", "The clouds are drawn by Céu on the phone: no photos or extra data to download."))
    }
}

// ---------------------------------------------------------------- Notifications

@Composable
private fun NotificationsPage(state: SettingsUiState, actions: SettingsActions) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        actions.setRainAlertsEnabled(granted)
    }
    Column {
        SwitchRow(
            tr("Avisos de chuva", "Rain alerts"),
            tr("Notifica quando se prevê chuva nas próximas 3 h na primeira localização da lista.", "Notifies you when rain is expected in the next 3 h at the first location in the list."),
            state.preferences.rainAlertsEnabled,
        ) { enabled ->
            val needsPermission = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else actions.setRainAlertsEnabled(enabled)
        }
        NavRow(tr("Notificações do sistema", "System notification settings"), tr("Som, vibração e importância dos avisos do Céu", "Sound, vibration and importance of Céu's alerts"), divider = false) {
            context.openSafely(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }
    }
}

// ---------------------------------------------------------------- Units and formats

@Composable
private fun UnitsPage(state: SettingsUiState, actions: SettingsActions) {
    val p = state.preferences
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Segmented(tr("Hora", "Time"), listOf(true, false), p.use24h, { if (it) tr("24 horas", "24-hour") else tr("12 horas", "12-hour") }) { v ->
            actions.updatePreferences { it.copy(use24h = v) }
        }
        Segmented(tr("Temperatura", "Temperature"), TemperatureUnit.entries, p.temperatureUnit, { if (it == TemperatureUnit.CELSIUS) "°C" else "°F" }) { v ->
            actions.updatePreferences { it.copy(temperatureUnit = v) }
        }
        Segmented(tr("Distância", "Distance"), DistanceUnit.entries, p.distanceUnit, { if (it == DistanceUnit.KM) "km" else "mi" }) { v ->
            actions.updatePreferences { it.copy(distanceUnit = v) }
        }
        Segmented(
            tr("Velocidade do vento", "Wind speed"),
            WindSpeedUnit.entries,
            p.windSpeedUnit,
            {
                when (it) {
                    WindSpeedUnit.KMH -> "km/h"
                    WindSpeedUnit.MS -> "m/s"
                    WindSpeedUnit.MPH -> "mph"
                    WindSpeedUnit.KNOTS -> tr("nós", "kn")
                    WindSpeedUnit.BEAUFORT -> "Bft"
                }
            },
        ) { v -> actions.updatePreferences { it.copy(windSpeedUnit = v) } }
        Segmented(tr("Precipitação", "Precipitation"), PrecipitationUnit.entries, p.precipitationUnit, { if (it == PrecipitationUnit.MM) "mm" else "in" }) { v ->
            actions.updatePreferences { it.copy(precipitationUnit = v) }
        }
        Segmented(
            tr("Mostrar nas previsões", "Show in the forecasts"),
            PrecipitationDisplay.entries,
            p.precipitationDisplay,
            { if (it == PrecipitationDisplay.CHANCE) tr("Probabilidade", "Chance") else tr("Quantidade", "Amount") },
        ) { v -> actions.updatePreferences { it.copy(precipitationDisplay = v) } }
        Note(
            tr(
                "Probabilidade de chuva (%) ou quantidade prevista (mm) por baixo da temperatura, hora a hora e por dia. O IPMA só dá a probabilidade: com o IPMA aparece sempre a probabilidade.",
                "Chance of rain (%) or expected amount (mm) under the temperature, hourly and daily. IPMA only gives the chance: with IPMA the chance is always shown.",
            ),
        )
        Segmented(tr("Índice de qualidade do ar", "Air quality index"), AqiScale.entries, p.aqiScale, { if (it == AqiScale.EU) tr("Europeu", "European") else tr("EUA", "US") }) { v ->
            actions.updatePreferences { it.copy(aqiScale = v) }
        }
        Note(tr("Europeu (EEA): 0–100+. EUA (EPA): 0–500.", "European (EEA): 0–100+. US (EPA): 0–500."))
    }
}

// ---------------------------------------------------------------- Data providers

@Composable
private fun ProvidersPage(onOpen: (SettingsPage) -> Unit) {
    val uriHandler = LocalUriHandler.current
    val id = DisplayStore.forecastModel.value ?: ModelCatalog.IPMA
    Column {
        NavRow(tr("Previsão meteorológica", "Weather forecast"), ModelCatalog.name(id)) { onOpen(SettingsPage.SOURCE) }
        NavRow(tr("Qualidade do ar e pólen", "Air quality and pollen"), "Copernicus CAMS (Open-Meteo)") { uriHandler.openUri("https://atmosphere.copernicus.eu/") }
        NavRow(tr("Pesquisa de locais", "Place search"), "Open-Meteo · GeoNames") { uriHandler.openUri("https://open-meteo.com/") }
        NavRow(tr("Mapa", "Map"), "OpenStreetMap", divider = false) { uriHandler.openUri("https://www.openstreetmap.org/copyright") }
        Note(tr("Nenhuma destas fontes pede conta nem chave.", "None of these sources needs an account or key."))
    }
}

private fun LazyListScope.sourcePage(state: SettingsUiState, actions: SettingsActions) {
    item {
        LaunchedEffect(Unit) { actions.loadModelPreviews() }
        Note(
            state.previewPlace?.let { tr("Temperatura agora em $it, segundo cada fonte.", "Temperature now in $it, according to each source.") }
                ?: tr("Escolha de onde vem a previsão. O IPMA é o recomendado em Portugal.", "Choose where the forecast comes from. IPMA is recommended in Portugal."),
        )
    }
    itemsIndexed(ModelCatalog.entries, key = { _, e -> e.id }) { i, e ->
        val context = LocalContext.current
        val selected = (DisplayStore.forecastModel.value ?: ModelCatalog.IPMA) == e.id
        val preview = state.previews[e.id]
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = selected, role = Role.RadioButton) {
                        DisplayStore.setForecastModel(context, e.id.takeIf { it != ModelCatalog.IPMA })
                    }
                    .padding(vertical = 12.dp),
            ) {
                RadioButton(selected = selected, onClick = null)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyLarge)
                    Text(e.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    preview?.condition?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                preview?.let { Text(it.temperature, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Light, modifier = Modifier.padding(start = 12.dp)) }
            }
            if (i < ModelCatalog.entries.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = DividerColor)
        }
    }
    item {
        Note(
            tr(
                "Fora de Portugal o IPMA não tem previsão e o Céu usa o Open-Meteo. As outras fontes chegam através do Open-Meteo (licença CC BY 4.0).",
                "Outside Portugal IPMA has no forecast and Céu uses Open-Meteo. The other sources come through Open-Meteo (CC BY 4.0 licence).",
            ),
        )
    }
}

// ---------------------------------------------------------------- Icons

@Composable
private fun IconsPage() {
    val context = LocalContext.current
    val samples = listOf(
        WeatherCondition.CLEAR to true,
        WeatherCondition.CLEAR to false,
        WeatherCondition.PARTLY_CLOUDY to true,
        WeatherCondition.CLOUDY to true,
        WeatherCondition.RAIN to true,
        WeatherCondition.THUNDERSTORM to true,
        WeatherCondition.SNOW to true,
    )
    Column {
        IconSet.entries.forEachIndexed { i, set ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = DisplayStore.iconSet == set, role = Role.RadioButton) { DisplayStore.setIconSet(context, set) }
                    .padding(vertical = 12.dp),
            ) {
                RadioButton(selected = DisplayStore.iconSet == set, onClick = null)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(iconSetLabel(set), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        samples.forEach { (c, day) -> WeatherIcon(c, day, size = 28.dp, set = set) }
                    }
                }
            }
            if (i < IconSet.entries.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = DividerColor)
        }
        Note(tr("Todos os conjuntos são desenhos do Céu e mexem-se, exceto no modo leve.", "Every set is Céu's own drawing and moves, except in lite mode."))
    }
}

// ---------------------------------------------------------------- Sections

private fun sectionLabel(s: HomeSection) = when (s) {
    HomeSection.HOURLY -> tr("Previsão horária", "Hourly forecast")
    HomeSection.DAILY -> tr("Previsão a 10 dias", "10-day forecast")
    HomeSection.RAIN_CHART -> tr("Gráfico da precipitação", "Precipitation chart")
    HomeSection.DETAILS -> tr("Detalhe", "Details")
    HomeSection.SUN_MOON -> tr("Sol e Lua", "Sun and Moon")
    HomeSection.AIR_QUALITY -> tr("Qualidade do ar", "Air quality")
    HomeSection.POLLEN -> tr("Pólen", "Pollen")
}

private fun LazyListScope.sectionsPage() {
    item { Note(tr("A temperatura e o nome do local ficam sempre no topo.", "The temperature and place name always stay at the top.")) }
    itemsIndexed(DisplayStore.sections, key = { _, s -> s.name }) { i, s ->
        val context = LocalContext.current
        val order = DisplayStore.sections
        val hidden = DisplayStore.hiddenSections
        val shown = s !in hidden
        fun move(by: Int) {
            val list = order.toMutableList()
            val j = (i + by).coerceIn(0, list.lastIndex)
            list.add(j, list.removeAt(i))
            DisplayStore.setSections(context, list, hidden)
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .toggleable(value = shown, role = Role.Checkbox) {
                            DisplayStore.setSections(context, order, if (it) hidden - s else hidden + s)
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Checkbox(checked = shown, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Text(sectionLabel(s), style = MaterialTheme.typography.bodyLarge)
                }
                IconButton(onClick = { move(-1) }, enabled = i > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = tr("Subir ${sectionLabel(s)}", "Move ${sectionLabel(s)} up"))
                }
                IconButton(onClick = { move(1) }, enabled = i < order.lastIndex) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("Descer ${sectionLabel(s)}", "Move ${sectionLabel(s)} down"))
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = DividerColor)
        }
    }
    item {
        val context = LocalContext.current
        TextButton(onClick = { DisplayStore.resetSections(context) }, modifier = Modifier.padding(top = 8.dp)) {
            Text(tr("Repor a ordem original", "Restore the original order"))
        }
    }
}

// ---------------------------------------------------------------- Troubleshooting

@Composable
private fun TroubleshootingPage() {
    val context = LocalContext.current
    Column {
        NavRow(tr("Atualizar todas as previsões agora", "Refresh every forecast now"), tr("Também atualiza o widget e verifica os avisos de chuva.", "Also refreshes the widget and checks rain alerts.")) {
            ForecastSyncWorker.runNow(context)
            Toast.makeText(context, tr("A atualizar…", "Refreshing…"), Toast.LENGTH_SHORT).show()
        }
        NavRow(
            tr("O widget ou os avisos atrasam-se", "The widget or alerts are late"),
            tr("Retire o Céu da otimização da bateria para o Android não adiar as atualizações.", "Take Céu out of battery optimisation so Android does not postpone updates."),
        ) { context.openSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        NavRow(
            tr("A localização não funciona", "Location does not work"),
            tr("Abra as permissões do Céu e permita a localização. Confirme também que a localização do telemóvel está ligada.", "Open Céu's permissions and allow location. Also check that the phone's location is on."),
        ) { context.openSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }
        SwitchRow(
            tr("Modo leve", "Lite mode"),
            tr("Sem animações no céu e nos ícones, para telemóveis mais lentos.", "No sky or icon animations, for slower phones."),
            PerformanceStore.liteMode,
        ) { PerformanceStore.setLiteMode(context, it) }
        NavRow(
            tr("Repor o ecrã principal", "Reset the main screen"),
            tr("Volta a mostrar todas as secções pela ordem original.", "Shows every section again in the original order."),
            divider = false,
        ) {
            DisplayStore.resetSections(context)
            DisplayStore.setSky(context, shown = true, animated = true)
            Toast.makeText(context, tr("Ecrã principal reposto.", "Main screen reset."), Toast.LENGTH_SHORT).show()
        }
    }
}

// ---------------------------------------------------------------- Personal data

@Composable
private fun PrivacyPage() {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
        Paragraph(
            tr("Sem conta, sem anúncios, sem estatísticas", "No account, no ads, no analytics"),
            tr("O Céu não tem contas, anúncios nem rastreio. Nada é enviado para o programador.", "Céu has no accounts, ads or tracking. Nothing is sent to the developer."),
        )
        Paragraph(
            tr("O que fica no telemóvel", "What stays on the phone"),
            tr("Os locais guardados, as definições e as últimas previsões (para abrir sem rede).", "Saved places, settings and the latest forecasts (to open without a connection)."),
        )
        Paragraph(
            tr("O que sai do telemóvel", "What leaves the phone"),
            tr(
                "Para obter a previsão, as coordenadas de cada local são enviadas à fonte escolhida (IPMA ou Open-Meteo) e ao Copernicus, através do Open-Meteo. A pesquisa de locais envia o texto pesquisado ao Open-Meteo. Procurar atualizações contacta o GitHub.",
                "To get the forecast, each place's coordinates are sent to the chosen source (IPMA or Open-Meteo) and to Copernicus, through Open-Meteo. Place search sends what you type to Open-Meteo. Checking for updates contacts GitHub.",
            ),
        )
        Paragraph(
            tr("Localização do dispositivo", "Device location"),
            tr("Só é usada se escolher «A minha localização», e só para a previsão desse local.", "Only used if you choose “My location”, and only for that place's forecast."),
        )
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = { confirm = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(tr("Apagar todos os dados", "Delete all data")) }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("Apagar todos os dados?", "Delete all data?")) },
            text = {
                Text(
                    tr(
                        "Apaga os locais guardados, as definições e as previsões guardadas. Não pode ser desfeito. O Céu fecha e volta ao início.",
                        "Deletes saved places, settings and stored forecasts. This cannot be undone. Céu closes and starts over.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).clearApplicationUserData()
                }) { Text(tr("Apagar", "Delete"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
}

// ---------------------------------------------------------------- About

private fun LazyListScope.aboutPage(state: SettingsUiState, updateState: UpdateUi, actions: SettingsActions) {
    item {
        val uriHandler = LocalUriHandler.current
        Column {
            Text("Céu", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
            Text(
                tr("Previsão do tempo simples, com dados abertos.", "Simple weather forecasts from open data."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionTitle(tr("Atualizações", "Updates"))
            UpdateSection(
                state = updateState,
                onCheck = actions::checkForUpdates,
                onDownload = actions::downloadUpdate,
                onCancel = actions::cancelDownload,
                onInstall = actions::installUpdate,
                onOpenPage = uriHandler::openUri,
            )
            NavRow(tr("Código-fonte", "Source code"), "github.com/pedrosilva817/Ceu") { uriHandler.openUri(REPO_URL) }
            SectionTitle(tr("Dados e atribuição", "Data and attribution"))
        }
    }
    state.attributions.forEach { a ->
        item(key = "attr-${a.name}") {
            val uriHandler = LocalUriHandler.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = tr("Abrir ${a.name}", "Open ${a.name}")) { uriHandler.openUri(a.url) }
                    .padding(vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.bodyLarge)
                    Text(a.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
    item(key = "attr-cams") {
        Column(Modifier.padding(vertical = 10.dp)) {
            Text("Copernicus CAMS", style = MaterialTheme.typography.bodyLarge)
            Text(
                tr("Qualidade do ar e pólen: Copernicus Atmosphere Monitoring Service, através do Open-Meteo.", "Air quality and pollen: Copernicus Atmosphere Monitoring Service, through Open-Meteo."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------- Building blocks

@Composable
private fun NavRow(title: String, subtitle: String?, divider: Boolean = true, onClick: () -> Unit) {
    Column {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (divider) HorizontalDivider(thickness = 0.5.dp, color = DividerColor)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
                .padding(vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                val alpha = if (enabled) 1f else 0.5f
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground.copy(alpha = alpha))
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)) }
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
        HorizontalDivider(thickness = 0.5.dp, color = DividerColor)
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun Paragraph(title: String, text: String) {
    Column {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(I18n.locale),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = 24.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Color(0xFFE8EAED),
                        activeContentColor = Color.Black,
                        activeBorderColor = Color(0xFF3A3F47),
                        inactiveContainerColor = Color.Transparent,
                        inactiveContentColor = Color.White,
                        inactiveBorderColor = Color(0xFF3A3F47),
                    ),
                ) { Text(text(option), maxLines = 1) }
            }
        }
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onDismiss: () -> Unit,
    note: String? = null,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = option == selected, role = Role.RadioButton) {
                                onSelect(option)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(14.dp))
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                note?.let { Note(it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } },
    )
}

private val DividerColor = Color(0xFF24282E)

private fun Context.openSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }
}

@Composable
private fun UpdateSection(
    state: UpdateUi,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val small = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Text(
            tr("Versão instalada: ${BuildConfig.VERSION_NAME}", "Installed version: ${BuildConfig.VERSION_NAME}"),
            style = MaterialTheme.typography.bodyLarge,
        )
        when (state) {
            UpdateUi.Idle -> Unit
            UpdateUi.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr("A procurar atualizações…", "Checking for updates…"), style = small)
            }
            UpdateUi.UpToDate -> Text(tr("Tem a versão mais recente.", "You have the latest version."), style = small, color = muted)
            UpdateUi.NoReleases -> Text(
                tr("Ainda não há versões publicadas.", "No versions have been published yet."),
                style = small,
                color = muted,
            )
            is UpdateUi.Available -> {
                val update = state.update
                val size = if (update.sizeBytes > 0) " (${UnitFormatter.decimal(update.sizeBytes / 1_048_576.0, 1)} MB)" else ""
                Text(
                    tr("Nova versão disponível: ${update.version}$size", "New version available: ${update.version}$size"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                update.notes?.let { Text(it, style = small, color = muted, maxLines = 8) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onDownload) { Text(tr("Transferir e instalar", "Download and install")) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onOpenPage(update.pageUrl) }) { Text(tr("Ver no GitHub", "View on GitHub")) }
                }
            }
            is UpdateUi.Downloading -> {
                Text(tr("A transferir a versão ${state.version}…", "Downloading version ${state.version}…"), style = small)
                val progress = state.progress
                if (progress == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                Text(tr("Mantenha este ecrã aberto até terminar.", "Keep this screen open until it finishes."), style = small, color = muted)
                TextButton(onClick = onCancel) { Text(tr("Cancelar", "Cancel")) }
            }
            is UpdateUi.Ready -> {
                Text(tr("Versão ${state.version} transferida.", "Version ${state.version} downloaded."), style = small)
                if (state.needsPermission) {
                    Text(
                        tr(
                            "Permita que o Céu instale apps no ecrã que abriu e depois toque em Instalar.",
                            "Allow Céu to install apps on the screen that opened, then tap Install.",
                        ),
                        style = small,
                        color = muted,
                    )
                }
                Button(onClick = onInstall) { Text(tr("Instalar", "Install")) }
            }
            is UpdateUi.Failed -> Text(state.message, style = small, color = MaterialTheme.colorScheme.error)
        }
        val busy = state is UpdateUi.Checking || state is UpdateUi.Downloading
        if (!busy && state !is UpdateUi.Available && state !is UpdateUi.Ready) {
            OutlinedButton(onClick = onCheck) { Text(tr("Procurar atualizações", "Check for updates")) }
        }
        if (state is UpdateUi.NoReleases || state is UpdateUi.Failed) {
            TextButton(onClick = { onOpenPage(AppUpdater.RELEASES_URL) }) { Text(tr("Abrir página de versões", "Open releases page")) }
        }
    }
}

