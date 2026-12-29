package pt.ceu.app.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ceu.app.data.prefs.PerformanceStore
import pt.ceu.app.data.prefs.ZoomStore
import pt.ceu.app.ui.theme.Zoomed
import pt.ceu.app.BuildConfig
import pt.ceu.app.MainActivity
import pt.ceu.app.data.prefs.LanguageStore
import pt.ceu.app.data.update.AppUpdater
import pt.ceu.app.domain.i18n.AppLanguage
import pt.ceu.app.domain.i18n.I18n
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.ui.common.UnitFormatter

private const val REPO_URL = "https://github.com/pedrosilva817/Ceu"

private val CardColour = Color(0xFF1C2029)
private val DividerColor = Color.White.copy(alpha = 0.10f)

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    SettingsContent(state = state, updateState = updateState, actions = viewModel, onBack = onBack)
}

/** One page with the few choices there are, in plain words. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    state: SettingsUiState,
    updateState: UpdateUi,
    actions: SettingsActions,
    onBack: () -> Unit,
) {
    Scaffold(
        containerColor = Color(0xFF0E1117),
        contentColor = Color.White,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0E1117),
                    scrolledContainerColor = Color(0xFF0E1117),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
                title = { Text(tr("Definições", "Settings"), style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    // A labelled button: "Voltar" is clearer than an arrow alone.
                    TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Voltar", "Back"), style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "zoom") { ZoomCard() }
            item(key = "alerts") { AlertsCard(state, actions) }
            item(key = "language") { LanguageCard() }
            item(key = "animations") { AnimationsCard() }
            item(key = "updates") {
                val uriHandler = LocalUriHandler.current
                SettingsCard(tr("Atualizações da app", "App updates")) {
                    UpdateSection(
                        state = updateState,
                        onCheck = actions::checkForUpdates,
                        onDownload = actions::downloadUpdate,
                        onCancel = actions::cancelDownload,
                        onInstall = actions::installUpdate,
                        onOpenPage = uriHandler::openUri,
                    )
                }
            }
            item(key = "about") { AboutCard(state) }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardColour)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun AlertsCard(state: SettingsUiState, actions: SettingsActions) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        actions.setRainAlertsEnabled(granted)
    }
    SettingsCard(tr("Avisos de chuva", "Rain alerts")) {
        SwitchRow(
            tr("Avisar quando vai chover", "Tell me when rain is coming"),
            tr(
                "O telemóvel avisa quando se prevê chuva nas próximas 3 horas, no primeiro local da sua lista.",
                "The phone lets you know when rain is expected in the next 3 hours at the first place in your list.",
            ),
            state.preferences.rainAlertsEnabled,
        ) { enabled ->
            val needsPermission = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else actions.setRainAlertsEnabled(enabled)
        }
        if (state.preferences.rainAlertsEnabled) {
            NavRow(
                tr("Os avisos não chegam?", "Alerts not arriving?"),
                tr(
                    "Toque aqui e escolha «Sem restrições» (ou «Não otimizar») para o Céu, para o telemóvel não atrasar os avisos.",
                    "Tap here and choose \"Unrestricted\" (or \"Don't optimise\") for Céu, so the phone does not hold back alerts.",
                ),
                divider = false,
            ) { context.openSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }
}

/** Minus and plus, with the change seen at once on this very page. */
@Composable
private fun ZoomCard() {
    val context = LocalContext.current
    val percent = ZoomStore.percent
    SettingsCard("Zoom") {
        Text(
            tr("Diminua para ver mais horas e dias no ecrã. Aumente para ver maior.", "Make it smaller to see more hours and days at once, or bigger to read more easily."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            FilledTonalIconButton(
                onClick = { ZoomStore.decrease(context) },
                enabled = percent > ZoomStore.MIN,
                modifier = Modifier.size(60.dp),
            ) { Icon(Icons.Filled.Remove, contentDescription = tr("Diminuir", "Smaller"), modifier = Modifier.size(30.dp)) }
            Text(
                "$percent%",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            FilledTonalIconButton(
                onClick = { ZoomStore.increase(context) },
                enabled = percent < ZoomStore.MAX,
                modifier = Modifier.size(60.dp),
            ) { Icon(Icons.Filled.Add, contentDescription = tr("Aumentar", "Bigger"), modifier = Modifier.size(30.dp)) }
        }
        if (percent != ZoomStore.DEFAULT) {
            TextButton(onClick = { ZoomStore.reset(context) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(tr("Voltar ao normal", "Back to normal"))
            }
        }
    }
}

@Composable
private fun AnimationsCard() {
    val context = LocalContext.current
    SettingsCard(tr("Animações", "Animations")) {
        SwitchRow(
            tr("Ícone animado", "Animated icon"),
            tr(
                "No ícone grande do tempo, o sol, as nuvens e a chuva mexem-se. Desligue se o telemóvel ficar lento ou para poupar bateria.",
                "In the big weather icon the sun, clouds and rain move. Turn it off if the phone feels slow or to save battery.",
            ),
            !PerformanceStore.liteMode,
        ) { on -> PerformanceStore.setLiteMode(context, !on) }
    }
}

@Composable
private fun LanguageCard() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    SettingsCard(tr("Idioma", "Language")) {
        NavRow(I18n.language.nativeName, tr("Toque para mudar", "Tap to change"), divider = false) { open = true }
    }
    if (open) {
        ChoiceDialog(
            title = tr("Idioma", "Language"),
            options = AppLanguage.entries,
            selected = I18n.language,
            label = { it.nativeName },
            onDismiss = { open = false },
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

@Composable
private fun AboutCard(state: SettingsUiState) {
    val uriHandler = LocalUriHandler.current
    SettingsCard(tr("Sobre o Céu", "About Céu")) {
        Text(
            tr(
                "A previsão e os avisos são do IPMA, o Instituto Português do Mar e da Atmosfera. O Céu não tem anúncios nem contas, e não envia nada ao programador.",
                "The forecast and warnings come from IPMA, Portugal's weather service. Céu has no ads or accounts, and sends nothing to the developer.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.attributions.forEach { a ->
            NavRow(a.name, a.text) { uriHandler.openUri(a.url) }
        }
        NavRow(tr("Código-fonte", "Source code"), "github.com/pedrosilva817/Ceu", divider = false) { uriHandler.openUri(REPO_URL) }
    }
}

// ---------------------------------------------------------------- Building blocks

@Composable
private fun NavRow(title: String, subtitle: String?, divider: Boolean = true, onClick: () -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(26.dp))
        }
        if (divider) HorizontalDivider(thickness = 1.dp, color = DividerColor)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .heightIn(min = 64.dp)
                .padding(vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(
                    if (checked) tr("Ligado", "On") else tr("Desligado", "Off"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (checked) Color(0xFF8CE99A) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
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
        title = { Zoomed { Text(title) } },
        text = {
            Zoomed { Column(Modifier.verticalScroll(rememberScrollState())) {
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
            } }
        },
        confirmButton = { Zoomed { TextButton(onClick = onDismiss) { Text(tr("Cancelar", "Cancel")) } } },
    )
}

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
    val small = MaterialTheme.typography.bodyMedium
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

