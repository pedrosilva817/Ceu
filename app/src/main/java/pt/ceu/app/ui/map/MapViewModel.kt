package pt.ceu.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import pt.ceu.app.domain.model.RadarFrame
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.RadarRepository
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.util.suspendRunCatching
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.SessionStore

enum class MapLayer(val label: String) {
    PRECIPITATION("Precipitação"),
    TEMPERATURE("Temperatura"),
}

data class MapMarkerUi(
    val locationId: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val temperature: String?,
    /** Valor em °C para a cor do marcador. */
    val temperatureC: Double?,
    val condition: WeatherCondition?,
    val isDay: Boolean,
    val isDeviceLocation: Boolean,
)

data class RadarFrameUi(
    /** "14:20" ou "14:40 (previsão)" */
    val label: String,
    val tileUrlTemplate: String,
    val isForecast: Boolean,
)

data class MapUiState(
    val layer: MapLayer = MapLayer.PRECIPITATION,
    val centerLatitude: Double = 39.5,
    val centerLongitude: Double = -8.0,
    val markers: List<MapMarkerUi> = emptyList(),
    val frames: List<RadarFrameUi> = emptyList(),
    val frameIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isLoadingRadar: Boolean = true,
    val radarError: String? = null,
) {
    val currentFrame: RadarFrameUi? get() = frames.getOrNull(frameIndex)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MapViewModel @Inject constructor(
    locationRepo: LocationRepository,
    forecastRepo: ForecastRepository,
    settings: SettingsRepository,
    session: SessionStore,
    private val radar: RadarRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val focusLocationId: Long? = savedState.get<Long>(ARG_LOCATION_ID)

    private data class RadarState(
        val frames: List<RadarFrame> = emptyList(),
        val loading: Boolean = true,
        val error: String? = null,
    )

    private val layer = MutableStateFlow(MapLayer.PRECIPITATION)
    private val radarState = MutableStateFlow(RadarState())
    private val frameIndex = MutableStateFlow(0)
    private val playing = MutableStateFlow(false)
    private var playJob: Job? = null

    private val markers: Flow<List<MapMarkerUi>> =
        combine(locationRepo.locations, session.activeModel, settings.preferences) { l, m, p -> Triple(l, m, p) }
            .flatMapLatest { (locations, model, prefs) ->
                if (locations.isEmpty()) return@flatMapLatest flowOf(emptyList<MapMarkerUi>())
                val fmt = UnitFormatter(prefs.temperatureUnit, prefs.windSpeedUnit)
                combine(locations.map { loc -> forecastRepo.observeCached(loc, model).map { loc to it } }) { pairs ->
                    pairs.map { (loc, f) ->
                        MapMarkerUi(
                            locationId = loc.id,
                            name = loc.name,
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            temperature = f?.current?.temperatureC?.let(fmt::temp),
                            temperatureC = f?.current?.temperatureC,
                            condition = f?.current?.condition,
                            isDay = f?.current?.isDay ?: true,
                            isDeviceLocation = loc.isDeviceLocation,
                        )
                    }
                }
            }

    val uiState: StateFlow<MapUiState> =
        combine(layer, markers, radarState, frameIndex, playing) { l, m, r, index, isPlaying ->
            val zone = ZoneId.systemDefault()
            val focus = m.firstOrNull { it.locationId == focusLocationId } ?: m.firstOrNull()
            MapUiState(
                layer = l,
                centerLatitude = focus?.latitude ?: MapUiState().centerLatitude,
                centerLongitude = focus?.longitude ?: MapUiState().centerLongitude,
                markers = m,
                frames = r.frames.map { f ->
                    val time = TimeFormat.time(f.time, zone)
                    RadarFrameUi(if (f.isForecast) "$time (previsão)" else time, f.tileUrlTemplate, f.isForecast)
                },
                frameIndex = index.coerceIn(0, (r.frames.size - 1).coerceAtLeast(0)),
                isPlaying = isPlaying,
                isLoadingRadar = r.loading,
                radarError = r.error,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState())

    init {
        loadRadar()
    }

    fun setLayer(value: MapLayer) {
        layer.value = value
        if (value != MapLayer.PRECIPITATION) pause()
    }

    fun loadRadar() {
        viewModelScope.launch {
            radarState.value = radarState.value.copy(loading = true, error = null)
            val result = suspendRunCatching { radar.frames() }
            val frames = result.getOrDefault(emptyList())
            radarState.value = RadarState(
                frames = frames,
                loading = false,
                error = result.exceptionOrNull()?.let { it.message ?: "Radar indisponível." }
                    ?: if (frames.isEmpty()) "Sem imagens de radar disponíveis." else null,
            )
            // Começa na observação mais recente (antes da previsão), como é habitual.
            frameIndex.value = frames.indexOfLast { !it.isForecast }.coerceAtLeast(0)
        }
    }

    fun selectFrame(index: Int) {
        pause()
        frameIndex.value = index
    }

    fun togglePlay() {
        if (playing.value) pause() else play()
    }

    private fun play() {
        val count = radarState.value.frames.size
        if (count < 2) return
        playing.value = true
        playJob?.cancel()
        playJob = viewModelScope.launch {
            while (isActive) {
                delay(FRAME_MS)
                frameIndex.value = (frameIndex.value + 1) % count
            }
        }
    }

    private fun pause() {
        playing.value = false
        playJob?.cancel()
        playJob = null
    }

    companion object {
        const val ARG_LOCATION_ID = "locationId"
        private const val FRAME_MS = 700L

        /** Limite da API pública da RainViewer. */
        const val RADAR_MAX_ZOOM = 7
    }
}
