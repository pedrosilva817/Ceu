package pt.ceu.app.ui.common

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.ProviderRegistry

/**
 * State shared between screens during the session:
 * - the forecast model (the app has a single one: the blend);
 * - a request to show a location (e.g. tapping a card in the Locations list).
 */
@Singleton
class SessionStore @Inject constructor(
    registry: ProviderRegistry,
    settings: SettingsRepository,
) {
    val activeModel: Flow<WeatherModel> = settings.preferences
        .map { registry.forecastModel(it.useIpma) }
        .distinctUntilChanged()

    private val _requestedLocationId = MutableStateFlow<Long?>(null)
    val requestedLocationId: StateFlow<Long?> = _requestedLocationId.asStateFlow()

    fun requestLocation(id: Long) {
        _requestedLocationId.value = id
    }

    fun consumeLocationRequest() {
        _requestedLocationId.value = null
    }
}
