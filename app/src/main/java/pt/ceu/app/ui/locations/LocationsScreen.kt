package pt.ceu.app.ui.locations

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.ui.components.ReorderState
import pt.ceu.app.ui.components.reorderHandle
import pt.ceu.app.ui.components.rememberReorderState
import pt.ceu.app.ui.components.skyColors
import pt.ceu.app.ui.theme.TextColors

@Composable
fun LocationsScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LocationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onLocationPermissionResult(it)
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is LocationsEvent.Open -> onBack()
                is LocationsEvent.Removed -> launch {
                    val result = snackbar.showSnackbar(
                        message = "${event.name} removida",
                        actionLabel = "Anular",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoRemove()
                }
                is LocationsEvent.Message -> launch { snackbar.showSnackbar(event.text) }
            }
        }
    }

    LocationsContent(
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onOpenSettings = onOpenSettings,
        onQueryChange = viewModel::onQueryChange,
        onClearQuery = viewModel::clearQuery,
        onPick = viewModel::addPlace,
        onOpen = viewModel::openLocation,
        onRemove = viewModel::remove,
        onMove = viewModel::move,
        onCommitMove = viewModel::commitMove,
        onMoveBy = viewModel::moveBy,
        onUseDeviceLocation = { permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationsContent(
    state: LocationsUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onPick: (PlaceSuggestion) -> Unit,
    onOpen: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onMove: (Long, Long) -> Unit,
    onCommitMove: () -> Unit,
    onMoveBy: (Long, Int) -> Unit,
    onUseDeviceLocation: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val hasDevice = state.locations.any { it.isDeviceLocation }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Localizações", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (editing) {
                        TextButton(onClick = { editing = false }) { Text("OK", fontWeight = FontWeight.SemiBold) }
                    } else {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Editar lista") },
                                    enabled = state.locations.count { !it.isDeviceLocation } > 0,
                                    onClick = {
                                        menuOpen = false
                                        editing = true
                                    },
                                )
                                if (!hasDevice) {
                                    DropdownMenuItem(
                                        text = { Text("Usar a minha localização") },
                                        onClick = {
                                            menuOpen = false
                                            onUseDeviceLocation()
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Definições") },
                                    onClick = {
                                        menuOpen = false
                                        onOpenSettings()
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (!editing) {
                SearchField(state.query, onQueryChange, onClearQuery, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
            if (state.isSearchActive && !editing) {
                SearchResults(state, onPick)
            } else {
                LocationList(
                    state = state,
                    editing = editing,
                    showDeviceButton = !hasDevice,
                    onOpen = onOpen,
                    onRemove = onRemove,
                    onMove = onMove,
                    onCommitMove = onCommitMove,
                    onMoveBy = onMoveBy,
                    onUseDeviceLocation = onUseDeviceLocation,
                )
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text("Pesquisar cidade ou localidade") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) { Icon(Icons.Filled.Close, contentDescription = "Limpar pesquisa") }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun SearchResults(state: LocationsUiState, onPick: (PlaceSuggestion) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        if (state.isSearching) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
            }
        }
        state.searchError?.let { error ->
            item {
                Text(
                    error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
        }
        items(state.results, key = { "${it.suggestion.latitude},${it.suggestion.longitude},${it.title}" }) { result ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Adicionar e abrir") { onPick(result.suggestion) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(result.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                if (result.subtitle.isNotBlank()) {
                    Text(result.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(Modifier.padding(start = 20.dp), color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}

@Composable
private fun LocationList(
    state: LocationsUiState,
    editing: Boolean,
    showDeviceButton: Boolean,
    onOpen: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onMove: (Long, Long) -> Unit,
    onCommitMove: () -> Unit,
    onMoveBy: (Long, Int) -> Unit,
    onUseDeviceLocation: () -> Unit,
) {
    val listState = rememberLazyListState()
    val favourites = state.locations.filter { !it.isDeviceLocation }
    val deviceIds = state.locations.filter { it.isDeviceLocation }.map { it.id }.toSet()
    val reorder = rememberReorderState(
        listState = listState,
        onMove = { from, to -> onMove(from as Long, to as Long) },
        canMoveTo = { key -> key is Long && key !in deviceIds },
        onEnd = onCommitMove,
    )

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (showDeviceButton && !editing) {
            item(key = "use-device") {
                TextButton(onClick = onUseDeviceLocation, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.NearMe, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Usar a minha localização")
                }
            }
        }
        if (state.locations.isEmpty() && !state.isLoading) {
            item(key = "empty") {
                Text(
                    "Ainda não há localizações. Pesquise uma cidade acima.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
        items(state.locations, key = { it.id }) { card ->
            val favIndex = favourites.indexOfFirst { it.id == card.id }
            val dragging = reorder.isDragging(card.id)
            val itemModifier = if (dragging) {
                Modifier
                    .zIndex(1f)
                    .graphicsLayer {
                        translationY = reorder.offsetY
                        scaleX = 1.03f
                        scaleY = 1.03f
                    }
            } else {
                Modifier.animateItem()
            }
            Box(itemModifier) {
                if (editing) {
                    EditableCard(card, reorder, onRemove)
                } else {
                    SwipeToRemove(onRemove = { onRemove(card.id) }) {
                        LocationCard(
                            card = card,
                            onCardClick = { onOpen(card.id) },
                            actions = buildList {
                                if (favIndex > 0) add(CustomAccessibilityAction("Mover para cima") { onMoveBy(card.id, -1); true })
                                if (favIndex in 0 until favourites.lastIndex) {
                                    add(CustomAccessibilityAction("Mover para baixo") { onMoveBy(card.id, 1); true })
                                }
                                add(CustomAccessibilityAction("Remover") { onRemove(card.id); true })
                            },
                        )
                    }
                }
            }
        }
        item(key = "attribution") {
            Text(
                "Pesquisa de localidades: Open-Meteo Geocoding (GeoNames)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToRemove(onRemove: () -> Unit, content: @Composable () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CardShape)
                    .background(Color(0xFFE5533D))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = Color.White)
            }
        },
    ) { content() }
}

private val CardShape = RoundedCornerShape(18.dp)

@Composable
private fun LocationCard(
    card: LocationCardUi,
    onCardClick: (() -> Unit)?,
    actions: List<CustomAccessibilityAction> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val colors = skyColors(card.sky)
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Altura mínima fixa, mas cresce com a escala de texto do sistema.
            .heightIn(min = 108.dp)
            .height(IntrinsicSize.Min)
            .clip(CardShape)
            .background(Brush.verticalGradient(colors))
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = card.contentDescription
                role = Role.Button
                if (onCardClick != null) onClick(label = "Abrir previsão") { onCardClick(); true }
                customActions = actions
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (card.isDeviceLocation) {
                    Icon(Icons.Filled.NearMe, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    if (card.isDeviceLocation) "A minha localização" else card.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                if (card.isDeviceLocation) card.name else card.localTime ?: card.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextColors.Primary,
            )
            Spacer(Modifier.height(8.dp))
            Spacer(Modifier.weight(1f))
            Text(card.condition ?: "", style = MaterialTheme.typography.bodyMedium, color = TextColors.Primary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                card.temperature ?: "--°",
                fontSize = 48.sp,
                fontWeight = FontWeight.Light,
                color = Color.White,
                lineHeight = 52.sp,
            )
            Spacer(Modifier.weight(1f))
            card.highLow?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextColors.Primary) }
        }
    }
}

@Composable
private fun EditableCard(card: LocationCardUi, reorder: ReorderState, onRemove: (Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onRemove(card.id) }) {
            Icon(Icons.Filled.RemoveCircle, contentDescription = "Remover ${card.name}", tint = Color(0xFFE5533D))
        }
        LocationCard(card, onCardClick = null, modifier = Modifier.weight(1f))
        if (!card.isDeviceLocation) {
            Icon(
                Icons.Filled.DragHandle,
                contentDescription = "Arrastar para reordenar ${card.name}",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(32.dp)
                    .reorderHandle(reorder, card.id),
            )
        } else {
            Spacer(Modifier.width(40.dp))
        }
    }
}
