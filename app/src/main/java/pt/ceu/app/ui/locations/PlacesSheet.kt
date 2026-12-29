package pt.ceu.app.ui.locations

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.ceu.app.domain.i18n.tr
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.ui.theme.TextColors
import pt.ceu.app.ui.theme.Zoomed

private val SheetColour = Color(0xFF161A22)
private val RowColour = Color(0xFF222733)
private val CurrentColour = Color(0xFF2F3A50)
private val ButtonColour = Color(0xFF2F6FD6)

/**
 * The places, in a panel over the main screen: tap a place to see it, "Adicionar uma terra" to search.
 * Replaces the old full-screen list with drag-to-reorder and menus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesSheet(
    currentLocationId: Long?,
    startWithSearch: Boolean,
    onDismiss: () -> Unit,
    viewModel: LocationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onLocationPermissionResult(it)
    }
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is LocationsEvent.Open -> close()
                is LocationsEvent.Removed -> Unit
                is LocationsEvent.Message -> message = event.text
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetColour,
    ) {
        Zoomed { PlacesSheetContent(
            state = state,
            currentLocationId = currentLocationId,
            startWithSearch = startWithSearch,
            message = message,
            onQueryChange = viewModel::onQueryChange,
            onClearQuery = viewModel::clearQuery,
            onPick = viewModel::addPlace,
            onOpen = viewModel::openLocation,
            onRemove = viewModel::remove,
            onUseDeviceLocation = {
                message = null
                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            onClose = close,
        ) }
    }
}

/** The panel's content without a ViewModel (used by screenshots). */
@Composable
fun PlacesSheetContent(
    state: LocationsUiState,
    currentLocationId: Long?,
    startWithSearch: Boolean = false,
    message: String? = null,
    onQueryChange: (String) -> Unit = {},
    onClearQuery: () -> Unit = {},
    onPick: (PlaceSuggestion) -> Unit = {},
    onOpen: (Long) -> Unit = {},
    onRemove: (Long) -> Unit = {},
    onUseDeviceLocation: () -> Unit = {},
    onClose: () -> Unit = {},
) {
    var searching by rememberSaveable { mutableStateOf(startWithSearch || state.locations.isEmpty()) }
    var toRemove by remember { mutableStateOf<LocationCardUi?>(null) }
    val hasDevice = state.locations.any { it.isDeviceLocation }

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (searching) tr("Adicionar uma terra", "Add a place") else tr("Os meus locais", "My places"),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                if (searching && state.locations.isNotEmpty()) {
                    onClearQuery()
                    searching = false
                } else {
                    onClose()
                }
            }) {
                Text(if (searching && state.locations.isNotEmpty()) tr("Voltar", "Back") else tr("Fechar", "Close"), style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.heightIn(min = 8.dp))

        if (searching) {
            SearchPanel(state, onQueryChange, onClearQuery, onPick)
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                items(state.locations, key = { it.id }) { place ->
                    PlaceRow(place, isCurrent = place.id == currentLocationId, onOpen = { onOpen(place.id) }, onRemove = { toRemove = place })
                }
            }
            Spacer(Modifier.heightIn(min = 16.dp))
            BigButton(tr("Adicionar uma terra", "Add a place"), { Icon(Icons.Filled.Add, null) }) { searching = true }
            if (!hasDevice) {
                Spacer(Modifier.heightIn(min = 8.dp))
                BigButton(tr("Usar onde estou", "Use where I am"), { Icon(Icons.Filled.NearMe, null) }, secondary = true, onClick = onUseDeviceLocation)
            }
            message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }

    toRemove?.let { place ->
        AlertDialog(
            onDismissRequest = { toRemove = null },
            title = { Zoomed { Text(tr("Remover ${place.name}?", "Remove ${place.name}?")) } },
            text = { Zoomed { Text(tr("Deixa de aparecer na lista. Pode voltar a adicioná-la quando quiser.", "It will leave the list. You can add it again any time.")) } },
            confirmButton = {
                Zoomed { TextButton(onClick = {
                    onRemove(place.id)
                    toRemove = null
                }) { Text(tr("Remover", "Remove")) } }
            },
            dismissButton = { Zoomed { TextButton(onClick = { toRemove = null }) { Text(tr("Cancelar", "Cancel")) } } },
        )
    }
}

@Composable
private fun PlaceRow(place: LocationCardUi, isCurrent: Boolean, onOpen: () -> Unit, onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) CurrentColour else RowColour)
            .clickable(onClickLabel = tr("Ver a previsão", "See the forecast"), onClick = onOpen)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .semantics(mergeDescendants = true) { contentDescription = place.contentDescription },
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (place.isDeviceLocation) {
                    Icon(Icons.Filled.NearMe, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    place.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val sub = if (place.isDeviceLocation) tr("Onde estou", "Where I am") else place.condition
            sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        place.temperature?.let {
            Text(it, style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp))
        }
        TextButton(onClick = onRemove) {
            Text(tr("Remover", "Remove"), style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary)
        }
    }
}

@Composable
private fun SearchPanel(
    state: LocationsUiState,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onPick: (PlaceSuggestion) -> Unit,
) {
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    TextField(
        value = state.query,
        onValueChange = onQueryChange,
        placeholder = { Text(tr("Escreva o nome da terra", "Type the name of the place")) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (state.query.isNotEmpty()) {
                IconButton(onClick = onClearQuery) { Icon(Icons.Filled.Close, contentDescription = tr("Apagar", "Clear")) }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = RowColour,
            unfocusedContainerColor = RowColour,
        ),
        textStyle = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
    )
    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.heightIn(min = 240.dp),
    ) {
        if (state.isSearching) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
            }
        }
        state.searchError?.let { error ->
            item { Text(error, style = MaterialTheme.typography.bodyMedium, color = TextColors.Secondary, modifier = Modifier.padding(8.dp)) }
        }
        items(state.results, key = { "${it.suggestion.latitude},${it.suggestion.longitude},${it.title}" }) { result ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RowColour)
                    .clickable(onClickLabel = tr("Adicionar", "Add")) { onPick(result.suggestion) }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(result.title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                if (result.subtitle.isNotBlank()) {
                    Text(result.subtitle, style = MaterialTheme.typography.bodySmall, color = TextColors.Secondary)
                }
            }
        }
    }
}

@Composable
private fun BigButton(label: String, icon: @Composable () -> Unit, secondary: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (secondary) RowColour else ButtonColour,
            contentColor = Color.White,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        icon()
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
