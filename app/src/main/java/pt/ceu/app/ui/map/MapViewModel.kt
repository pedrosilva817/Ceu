package pt.ceu.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.ui.common.SessionStore
import pt.ceu.app.ui.common.UnitFormatter

data class MapMarkerUi(
    val locationId: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val temperature: String?,
    /** Valor em °C para a cor do marcador. */
    val temperatureC: Double?,
    val condition: WeatherCondition?,
    val isDeviceLocation: Boolean,
)

data class MapUiState(
    val centerLatitude: Double = 39.5,
    val centerLongitude: Double = -8.0,
    val markers: List<MapMarkerUi> = emptyList(),
)

/** Mapa com a temperatura atual de cada localização guardada. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MapViewModel @Inject constructor(
    locationRepo: LocationRepository,
    forecastRepo: ForecastRepository,
    settings: SettingsRepository,
    session: SessionStore,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val focusLocationId: Long? = savedState.get<Long>(ARG_LOCATION_ID)

    val uiState: StateFlow<MapUiState> =
        combine(locationRepo.locations, session.activeModel, settings.preferences) { l, m, p -> Triple(l, m, p) }
            .flatMapLatest { (locations, model, prefs) ->
                if (locations.isEmpty()) return@flatMapLatest flowOf(MapUiState())
                val fmt = UnitFormatter(prefs.temperatureUnit, prefs.windSpeedUnit)
                combine(locations.map { loc -> forecastRepo.observeCached(loc, model).map { loc to it } }) { pairs ->
                    val markers = pairs.map { (loc, f) ->
                        MapMarkerUi(
                            locationId = loc.id,
                            name = loc.name,
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            temperature = f?.current?.temperatureC?.let(fmt::temp),
                            temperatureC = f?.current?.temperatureC,
                            condition = f?.current?.condition,
                            isDeviceLocation = loc.isDeviceLocation,
                        )
                    }
                    val focus = markers.firstOrNull { it.locationId == focusLocationId } ?: markers.first()
                    MapUiState(focus.latitude, focus.longitude, markers)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState())

    companion object {
        const val ARG_LOCATION_ID = "locationId"
    }
}
