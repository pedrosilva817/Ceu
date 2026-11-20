package pt.ceu.app.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import pt.ceu.app.BuildConfig
import pt.ceu.app.ui.components.temperatureColor
import pt.ceu.app.ui.theme.TextColors

/** Tiles de radar da RainViewer para uma imagem (frame). */
private class RainViewerTileSource(private val template: String) :
    OnlineTileSourceBase("RainViewer-${template.hashCode()}", 0, MapViewModel.RADAR_MAX_ZOOM, 256, ".png", arrayOf("")) {
    override fun getTileURLString(pMapTileIndex: Long): String = template
        .replace("{z}", MapTileIndex.getZoom(pMapTileIndex).toString())
        .replace("{x}", MapTileIndex.getX(pMapTileIndex).toString())
        .replace("{y}", MapTileIndex.getY(pMapTileIndex).toString())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(onBack: () -> Unit, viewModel: MapViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val mapView = rememberMapView(context)

    // Uma camada de tiles por imagem de radar; só a atual fica visível (troca sem recarregar).
    val radarOverlays = remember { mutableMapOf<String, TilesOverlay>() }
    val markers = remember { mutableListOf<Marker>() }

    LaunchedEffect(state.centerLatitude, state.centerLongitude) {
        mapView.controller.setCenter(GeoPoint(state.centerLatitude, state.centerLongitude))
    }

    LaunchedEffect(state.layer, state.currentFrame?.tileUrlTemplate) {
        radarOverlays.values.forEach { it.isEnabled = false }
        val template = state.currentFrame?.tileUrlTemplate
        if (state.layer == MapLayer.PRECIPITATION && template != null) {
            val overlay = radarOverlays.getOrPut(template) {
                TilesOverlay(MapTileProviderBasic(context, RainViewerTileSource(template)), context).apply {
                    setLoadingBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setLoadingLineColor(android.graphics.Color.TRANSPARENT)
                }.also { mapView.overlays.add(0, it) }
            }
            overlay.isEnabled = true
        }
        mapView.invalidate()
    }

    LaunchedEffect(state.markers, state.layer) {
        mapView.overlays.removeAll(markers)
        markers.clear()
        state.markers.forEach { m ->
            val icon = if (state.layer == MapLayer.TEMPERATURE && m.temperature != null) {
                pillBitmap(context, m.temperature, m.temperatureC?.let { temperatureColor(it).toArgb() } ?: 0xFF607D8B.toInt())
            } else {
                dotBitmap(context)
            }
            markers += Marker(mapView).apply {
                position = GeoPoint(m.latitude, m.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                this.icon = BitmapDrawable(context.resources, icon)
                title = listOfNotNull(m.name, m.temperature, m.condition?.label).joinToString(" · ")
            }
        }
        mapView.overlays.addAll(markers)
        mapView.invalidate()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "Mapa de ${state.layer.label.lowercase()} com ${state.markers.size} localizações"
                },
        )

        // Topo: voltar + camadas
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = Color(0xCC1B2333)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                    }
                }
                Spacer(Modifier.width(12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    MapLayer.entries.forEachIndexed { i, layer ->
                        SegmentedButton(
                            selected = state.layer == layer,
                            onClick = { viewModel.setLayer(layer) },
                            shape = SegmentedButtonDefaults.itemShape(i, MapLayer.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = Color.White,
                                activeContentColor = Color(0xFF1B2333),
                                inactiveContainerColor = Color(0xCC1B2333),
                                inactiveContentColor = Color.White,
                            ),
                        ) { Text(layer.label) }
                    }
                }
            }
        }

        // Fundo: linha temporal do radar ou legenda de temperatura
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xE61B2333))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (state.layer) {
                MapLayer.PRECIPITATION -> RadarControls(state, viewModel::togglePlay, viewModel::selectFrame, viewModel::loadRadar)
                MapLayer.TEMPERATURE -> TemperatureLegend()
            }
            Text(
                "© contribuidores do OpenStreetMap" + if (state.layer == MapLayer.PRECIPITATION) " · Radar: RainViewer" else "",
                style = MaterialTheme.typography.labelSmall,
                color = TextColors.Tertiary,
            )
        }
    }
}

@Composable
private fun RadarControls(state: MapUiState, onTogglePlay: () -> Unit, onSelect: (Int) -> Unit, onRetry: () -> Unit) {
    when {
        state.isLoadingRadar -> Text("A carregar radar…", color = Color.White, style = MaterialTheme.typography.bodyMedium)
        state.radarError != null -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(state.radarError, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onRetry) { Text("Tentar novamente", color = Color.White) }
        }
        else -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pausar animação" else "Reproduzir animação",
                        tint = Color.White,
                    )
                }
                val count = state.frames.size
                Slider(
                    value = state.frameIndex.toFloat(),
                    onValueChange = { onSelect(it.roundToInt()) },
                    valueRange = 0f..(count - 1).coerceAtLeast(1).toFloat(),
                    steps = (count - 2).coerceAtLeast(0),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Hora do radar: ${state.currentFrame?.label.orEmpty()}" },
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    state.currentFrame?.label.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Legend(
                colors = listOf(Color(0xFF9BE1FF), Color(0xFF2E7DFF), Color(0xFFFFE04A), Color(0xFFFF6A3D), Color(0xFFD43BFF)),
                start = "Fraca",
                end = "Forte",
            )
        }
    }
}

@Composable
private fun TemperatureLegend() {
    Legend(
        colors = listOf(-10.0, 0.0, 10.0, 18.0, 24.0, 30.0, 38.0).map(::temperatureColor),
        start = "-10°",
        end = "38°",
    )
}

@Composable
private fun Legend(colors: List<Color>, start: String, end: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(start, color = Color.White, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colors)),
        )
        Spacer(Modifier.width(8.dp))
        Text(end, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun rememberMapView(context: Context): MapView {
    val mapView = remember {
        Configuration.getInstance().apply {
            load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = BuildConfig.APPLICATION_ID
            // Cache em armazenamento interno: sem permissões de armazenamento em nenhuma versão.
            osmdroidBasePath = context.filesDir
            osmdroidTileCache = java.io.File(context.cacheDir, "osmdroid")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 3.0
            maxZoomLevel = 12.0
            controller.setZoom(6.5)
            // Mapa escuro, para combinar com a app e realçar o radar.
            overlayManager.tilesOverlay.setColorFilter(TilesOverlay.INVERT_COLORS)
            setTilesScaledToDpi(true)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }
    return mapView
}

/** Marcador "pílula" com a temperatura, na cor da escala. */
private fun pillBitmap(context: Context, text: String, color: Int): Bitmap {
    val d = context.resources.displayMetrics.density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 14f * d
        typeface = Typeface.DEFAULT_BOLD
        this.color = android.graphics.Color.WHITE
    }
    val w = (paint.measureText(text) + 20f * d).roundToInt()
    val h = (26f * d).roundToInt()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, bg)
    val shadow = Paint(paint).apply { this.color = 0x66000000 }
    val baseline = h / 2f - (paint.descent() + paint.ascent()) / 2f
    canvas.drawText(text, 10f * d, baseline + d, shadow)
    canvas.drawText(text, 10f * d, baseline, paint)
    return bitmap
}

/** Ponto branco com contorno, para localizações na camada de precipitação. */
private fun dotBitmap(context: Context): Bitmap {
    val d = context.resources.displayMetrics.density
    val size = (14f * d).roundToInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B2333.toInt() }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, ring)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2.5f * d, fill)
    return bitmap
}
