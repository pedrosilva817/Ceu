package pt.ceu.app.ui.map

import pt.ceu.app.domain.i18n.tr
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import pt.ceu.app.BuildConfig
import pt.ceu.app.ui.components.temperatureColor
import pt.ceu.app.ui.theme.TextColors

/** Map with the current temperature of each saved location. */
@Composable
fun MapScreen(onBack: () -> Unit, viewModel: MapViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val mapView = rememberMapView(context)
    val markers = remember { mutableListOf<Marker>() }

    LaunchedEffect(state.centerLatitude, state.centerLongitude) {
        mapView.controller.setCenter(GeoPoint(state.centerLatitude, state.centerLongitude))
    }

    LaunchedEffect(state.markers) {
        mapView.overlays.removeAll(markers)
        markers.clear()
        state.markers.forEach { m ->
            val color = m.temperatureC?.let { temperatureColor(it).toArgb() } ?: 0xFF607D8B.toInt()
            markers += Marker(mapView).apply {
                position = GeoPoint(m.latitude, m.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = BitmapDrawable(context.resources, pillBitmap(context, m.temperature ?: "--°", color))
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
                .semantics { contentDescription = tr("Mapa de temperaturas com ${state.markers.size} localizações", "Temperature map with ${state.markers.size} locations") },
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(12.dp),
        ) {
            Surface(shape = CircleShape, color = Color(0xCC1B2333)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Voltar", "Back"), tint = Color.White)
                }
            }
            Spacer(Modifier.width(12.dp))
            Surface(shape = CircleShape, color = Color(0xCC1B2333)) {
                Text(
                    tr("Temperaturas", "Temperatures"),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("-10°", color = Color.White, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(-10.0, 0.0, 10.0, 18.0, 24.0, 30.0, 38.0).map(::temperatureColor)),
                        ),
                )
                Spacer(Modifier.width(8.dp))
                Text("38°", color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            Text(
                tr("© contribuidores do OpenStreetMap", "© OpenStreetMap contributors"),
                style = MaterialTheme.typography.labelSmall,
                color = TextColors.Tertiary,
            )
        }
    }
}

@Composable
private fun rememberMapView(context: Context): MapView {
    val mapView = remember {
        Configuration.getInstance().apply {
            load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = BuildConfig.APPLICATION_ID
            // Cache in internal storage: no storage permissions on any version.
            osmdroidBasePath = context.filesDir
            osmdroidTileCache = java.io.File(context.cacheDir, "osmdroid")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 3.0
            maxZoomLevel = 14.0
            controller.setZoom(7.0)
            // Dark map, to match the app.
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

/** "Pill" marker with the temperature, in the scale colour. */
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
