package pt.ceu.app.ui.main

import pt.ceu.app.domain.i18n.tr
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.SourceAvailability
import pt.ceu.app.domain.model.UserPreferences
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.repository.WidgetUpdater
import pt.ceu.app.ui.common.SessionStore
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.fullLabel
import pt.ceu.app.ui.common.key

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val locationRepo: LocationRepository,
    private val forecastRepo: ForecastRepository,
    settings: SettingsRepository,
    private val registry: ProviderRegistry,
    private val session: SessionStore,
    private val widgetUpdater: WidgetUpdater,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private data class StatusKey(val locationId: Long, val modelKey: String)
    private data class PageStatus(val refreshing: Boolean = false, val error: WeatherError? = null)
    private data class PagesData(val model: WeatherModel, val pages: List<Pair<SavedLocation, Forecast?>>)

    private val statuses = MutableStateFlow<Map<StatusKey, PageStatus>>(emptyMap())
    private val currentPage: StateFlow<Int> = savedState.getStateFlow(KEY_PAGE, 0)

    /** Refreshes relative texts ("Atualizado há 5 min", "Agora"). */
    private val ticker: Flow<Instant> = flow {
        while (true) {
            emit(Instant.now())
            delay(30_000)
        }
    }

    private val pagesData: Flow<PagesData> =
        combine(locationRepo.locations, session.activeModel, ::Pair).flatMapLatest { (locations, model) ->
            if (locations.isEmpty()) {
                flowOf(PagesData(model, emptyList()))
            } else {
                combine(locations.map { loc -> forecastRepo.observeCached(loc, model).map { loc to it } }) {
                    PagesData(model, it.toList())
                }
            }
        }

    val uiState: StateFlow<MainUiState> =
        combine(pagesData, statuses, settings.preferences, registry.availability(), ticker) { data, st, prefs, avail, now ->
            build(data, st, prefs, avail, now)
        }
            .combine(currentPage) { state, page ->
                state.copy(currentPage = page.coerceIn(0, (state.pages.size - 1).coerceAtLeast(0)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    init {
        // On open: refresh the device location (if permission was granted).
        viewModelScope.launch { locationRepo.refreshDeviceLocation() }

        // Whenever the visible page or the model changes: refresh if the cache is stale.
        viewModelScope.launch {
            combine(locationRepo.locations, session.activeModel, currentPage) { locations, model, page ->
                locations.getOrNull(page.coerceIn(0, (locations.size - 1).coerceAtLeast(0)))?.let { it to model }
            }
                .filterNotNull()
                .distinctUntilChanged { a, b ->
                    a.first.id == b.first.id && a.first.cacheKey == b.first.cacheKey && a.second == b.second
                }
                .collect { (location, model) -> launch { refreshIfStale(location, model) } }
        }

        // Requests coming from other screens (e.g. tapping a location in the list).
        viewModelScope.launch {
            session.requestedLocationId.filterNotNull().collect { id ->
                val index = locationRepo.locations.first().indexOfFirst { it.id == id }
                if (index >= 0) onPageChanged(index)
                session.consumeLocationRequest()
            }
        }
    }

    fun onPageChanged(index: Int) {
        savedState[KEY_PAGE] = index
    }

    /** Pull-to-refresh or the "Tentar novamente" (retry) button. */
    fun refresh(locationId: Long? = uiState.value.currentLocationId) {
        viewModelScope.launch {
            val locations = locationRepo.locations.first()
            var location = locations.firstOrNull { it.id == locationId } ?: return@launch
            if (location.isDeviceLocation) {
                location = locationRepo.refreshDeviceLocation() ?: location
            }
            doRefresh(location, session.activeModel.first())
        }
    }

    fun selectModel(model: WeatherModel) = session.selectModel(model)

    fun onLocationPermissionResult(granted: Boolean) {
        if (!granted) return
        viewModelScope.launch {
            val device = locationRepo.refreshDeviceLocation() ?: return@launch
            val index = locationRepo.locations.first().indexOfFirst { it.id == device.id }
            if (index >= 0) onPageChanged(index)
        }
    }

    private suspend fun refreshIfStale(location: SavedLocation, model: WeatherModel) {
        val cached = forecastRepo.observeCached(location, model).first()
        val age = cached?.let { Duration.between(it.fetchedAt, Instant.now()) }
        if (age == null || age > STALE_AFTER) doRefresh(location, model)
    }

    private suspend fun doRefresh(location: SavedLocation, model: WeatherModel) {
        val key = StatusKey(location.id, model.key)
        if (statuses.value[key]?.refreshing == true) return
        statuses.update { it + (key to PageStatus(refreshing = true)) }
        val error: WeatherError? = try {
            forecastRepo.refresh(location, model)
            widgetUpdater.update()
            null
        } catch (e: CancellationException) {
            statuses.update { it - key }
            throw e
        } catch (e: WeatherError) {
            e
        } catch (e: Exception) {
            WeatherError.Unknown(e)
        }
        statuses.update { it + (key to PageStatus(refreshing = false, error = error)) }
    }

    private fun build(
        data: PagesData,
        statuses: Map<StatusKey, PageStatus>,
        prefs: UserPreferences,
        availability: List<SourceAvailability>,
        now: Instant,
    ): MainUiState {
        val model = data.model
        val mapper = ForecastUiMapper(UnitFormatter(prefs.temperatureUnit, prefs.windSpeedUnit), now)
        val pages = data.pages.map { (location, forecast) ->
            val status = statuses[StatusKey(location.id, model.key)]
            LocationPageUi(
                locationId = location.id,
                name = location.name,
                isDeviceLocation = location.isDeviceLocation,
                forecast = forecast?.let { mapper.map(location, it, model.fullLabel) },
                isRefreshing = status?.refreshing == true,
                error = status?.error?.let { errorUi(it, model) },
            )
        }
        return MainUiState(
            isLoading = false,
            pages = pages,
            activeModel = model,
            activeModelLabel = model.fullLabel,
            sources = availability.map { a ->
                SourceOptionUi(
                    source = a.source,
                    name = a.source.displayName,
                    models = a.models,
                    enabled = a.isConfigured,
                    hint = if (a.isConfigured) null else tr("Requer chave de API (Definições)", "Requires an API key (Settings)"),
                )
            },
        )
    }

    private fun errorUi(error: WeatherError, model: WeatherModel): ErrorUi {
        val suggestsFallback = error is WeatherError.MissingApiKey ||
            error is WeatherError.InvalidApiKey ||
            error is WeatherError.RateLimited ||
            error is WeatherError.OutsideCoverage
        return ErrorUi(
            message = error.message.orEmpty(),
            canRetry = error !is WeatherError.MissingApiKey && error !is WeatherError.OutsideCoverage,
            fallback = if (suggestsFallback && model.source != ForecastSource.OPEN_METEO) {
                registry.model(ForecastSource.OPEN_METEO, null)
            } else {
                null
            },
        )
    }

    private companion object {
        const val KEY_PAGE = "page"
        val STALE_AFTER: Duration = Duration.ofMinutes(30)
    }
}
