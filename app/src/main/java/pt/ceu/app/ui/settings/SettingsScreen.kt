package pt.ceu.app.ui.settings

import pt.ceu.app.domain.i18n.tr
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pt.ceu.app.BuildConfig
import pt.ceu.app.MainActivity
import pt.ceu.app.data.prefs.LanguageStore
import pt.ceu.app.data.update.AppUpdater
import pt.ceu.app.domain.i18n.AppLanguage
import pt.ceu.app.domain.i18n.I18n
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.TemperatureUnit
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.model.WindSpeedUnit
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.fullLabel

private const val WINDY_KEYS_URL = "https://api.windy.com/keys"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setRainAlertsEnabled(granted)
    }
    fun onRainAlertsChange(enabled: Boolean) {
        val needsPermission = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setRainAlertsEnabled(enabled)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Definições", "Settings"), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Voltar", "Back")) }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // ---------- Source ----------
            item { SectionTitle(tr("Fonte e modelo por defeito", "Default source and model")) }
            state.sources.forEach { source ->
                item(key = "src-${source.source}") {
                    Text(
                        source.source.displayName.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    if (!source.isConfigured) {
                        Text(
                            tr("Introduza a chave da Windy abaixo para ativar.", "Enter the Windy key below to enable it."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                source.models.forEach { model ->
                    item(key = "model-${model.source}-${model.id}") {
                        RadioRow(
                            title = model.fullLabel,
                            subtitle = model.coverage,
                            selected = model == state.defaultModel,
                            enabled = source.isConfigured,
                            onClick = { viewModel.setDefaultModel(model) },
                        )
                    }
                }
            }

            // ---------- Windy key ----------
            item { SectionTitle(tr("Chave da Windy", "Windy key")) }
            item {
                WindyKeySection(
                    state = state,
                    onSave = viewModel::saveWindyKey,
                    onClear = viewModel::clearWindyKey,
                    onOpenKeys = { uriHandler.openUri(WINDY_KEYS_URL) },
                )
            }

            // ---------- Units ----------
            item { SectionTitle(tr("Unidades", "Units")) }
            item {
                LabeledSegmented(
                    label = tr("Temperatura", "Temperature"),
                    options = TemperatureUnit.entries,
                    selected = state.preferences.temperatureUnit,
                    text = { if (it == TemperatureUnit.CELSIUS) "°C" else "°F" },
                    onSelect = viewModel::setTemperatureUnit,
                )
            }
            item {
                LabeledSegmented(
                    label = tr("Vento", "Wind"),
                    options = WindSpeedUnit.entries,
                    selected = state.preferences.windSpeedUnit,
                    text = {
                        when (it) {
                            WindSpeedUnit.KMH -> "km/h"
                            WindSpeedUnit.MS -> "m/s"
                            WindSpeedUnit.KNOTS -> tr("nós", "knots")
                        }
                    },
                    onSelect = viewModel::setWindSpeedUnit,
                )
            }
            item {
                Text(
                    tr("Precipitação em mm, pressão em hPa e visibilidade em km.", "Precipitation in mm, pressure in hPa and visibility in km."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ---------- Language and theme ----------
            item { SectionTitle(tr("Aspeto", "Appearance")) }
            item {
                LabeledSegmented(
                    label = tr("Idioma", "Language"),
                    options = AppLanguage.entries,
                    selected = I18n.language,
                    text = { it.nativeName },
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
            item {
                LabeledSegmented(
                    label = tr("Tema", "Theme"),
                    options = ThemePreference.entries,
                    selected = state.preferences.theme,
                    text = {
                        when (it) {
                            ThemePreference.SYSTEM -> tr("Sistema", "System")
                            ThemePreference.LIGHT -> tr("Claro", "Light")
                            ThemePreference.DARK -> tr("Escuro", "Dark")
                        }
                    },
                    onSelect = viewModel::setTheme,
                )
            }

            // ---------- Notifications ----------
            item { SectionTitle(tr("Notificações", "Notifications")) }
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = state.preferences.rainAlertsEnabled,
                            role = Role.Switch,
                            onValueChange = ::onRainAlertsChange,
                        )
                        .padding(vertical = 8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Avisos de chuva", "Rain alerts"), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            tr("Notifica quando se prevê chuva nas próximas 3 h na primeira localização da lista.", "Notifies you when rain is expected in the next 3 h at the first location in the list."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = state.preferences.rainAlertsEnabled, onCheckedChange = null)
                }
            }

            // ---------- Updates ----------
            item { SectionTitle(tr("Atualizações", "Updates")) }
            item {
                UpdateSection(
                    state = updateState,
                    onCheck = viewModel::checkForUpdates,
                    onDownload = viewModel::downloadUpdate,
                    onCancel = viewModel::cancelDownload,
                    onInstall = viewModel::installUpdate,
                    onOpenPage = uriHandler::openUri,
                )
            }

            // ---------- Attribution ----------
            item { SectionTitle(tr("Dados e atribuição", "Data and attribution")) }
            state.attributions.forEach { a ->
                item(key = "attr-${a.name}") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = tr("Abrir ${a.name}", "Open ${a.name}")) { uriHandler.openUri(a.url) }
                            .padding(vertical = 8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(a.name, style = MaterialTheme.typography.bodyLarge)
                            Text(a.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
            item {
                Text(
                    "Céu ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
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

@Composable
private fun SectionTitle(text: String) {
    Column(Modifier.padding(top = 20.dp, bottom = 4.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        HorizontalDivider(Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun RadioRow(title: String, subtitle: String?, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column {
            val alpha = if (enabled) 1f else 0.5f
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground.copy(alpha = alpha))
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> LabeledSegmented(
    label: String,
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 6.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                SegmentedButton(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(text(option)) }
            }
        }
    }
}

@Composable
private fun WindyKeySection(
    state: SettingsUiState,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onOpenKeys: () -> Unit,
) {
    var key by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val status = when {
            state.hasCustomWindyKey -> tr("Chave guardada neste dispositivo (cifrada).", "Key stored on this device (encrypted).")
            state.windyKeyConfigured -> tr("A usar a chave de local.properties (compilação de desenvolvimento).", "Using the key from local.properties (development build).")
            else -> tr("Sem chave. A Windy fica desativada; a Open-Meteo funciona sem chave.", "No key. Windy is disabled; Open-Meteo works without one.")
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        Text(
            tr(
                "Crie uma chave da Point Forecast API em api.windy.com/keys. A chave de teste gratuita devolve " +
                    "dados baralhados de propósito; só serve para experimentar a integração.",
                "Create a Point Forecast API key at api.windy.com/keys. The free trial key returns deliberately " +
                    "scrambled data; it is only useful for trying out the integration.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onOpenKeys) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Obter chave", "Get a key"))
        }
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(if (state.hasCustomWindyKey) tr("Nova chave", "New key") else tr("Chave da API", "API key")) },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (visible) tr("Ocultar chave", "Hide key") else tr("Mostrar chave", "Show key"),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    onSave(key)
                    key = ""
                },
                enabled = key.isNotBlank() && state.keyCheck != KeyCheck.Checking,
            ) { Text(tr("Guardar e testar", "Save and test")) }
            if (state.hasCustomWindyKey) {
                OutlinedButton(onClick = onClear) { Text(tr("Remover", "Remove")) }
            }
        }
        when (val check = state.keyCheck) {
            KeyCheck.Idle -> Unit
            KeyCheck.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr("A testar a chave…", "Testing the key…"), style = MaterialTheme.typography.bodySmall)
            }
            KeyCheck.Valid -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color(0xFF43A047))
                Spacer(Modifier.width(8.dp))
                Text(tr("Chave válida. A Windy está disponível no seletor de fontes.", "Valid key. Windy is now available in the source picker."), style = MaterialTheme.typography.bodySmall)
            }
            is KeyCheck.Invalid -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(check.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
