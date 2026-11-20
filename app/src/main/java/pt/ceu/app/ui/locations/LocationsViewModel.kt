package pt.ceu.app.ui.locations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.ceu.app.domain.error.WeatherError
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.PlaceSuggestion
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.util.suspendRunCatching
import pt.ceu.app.ui.common.SessionStore
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.TimeFormat
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.skyKindOf

data class LocationsUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<PlaceResultUi> = emptyList(),
    val searchError: String? = null,
    val locations: List<LocationCardUi> = emptyList(),
    val isLoading: Boolean = true,
) {
    val isSearchActive: Boolean get() = query.isNotBlank()
}

data class PlaceResultUi(
    val suggestion: PlaceSuggestion,
    val title: String,
    /** "Lisboa, Portugal" */
    val subtitle: String,
)

data class LocationCardUi(
    val id: Long,
    val name: String,
    /** "A minha localização" ou a hora local, como na app de referência. */
    val subtitle: String,
    val localTime: String?,
    val condition: String?,
    val temperature: String?,
    val highLow: String?,
    val sky: SkyKind,
    val isDeviceLocation: Boolean,
    val contentDescription: String,
)

sealed interface LocationsEvent {
    /** Voltar ao ecrã principal a mostrar esta localização. */
    data class Open(val locationId: Long) : LocationsEvent
    /** Mostrar snackbar "X removida" com "Anular". */
    data class Removed(val name: String) : LocationsEvent
    data class Message(val text: String) : LocationsEvent
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class LocationsViewModel @Inject constructor(
    private val locationRepo: LocationRepository,
    private val forecastRepo: ForecastRepository,
    settings: SettingsRepository,
    private val session: SessionStore,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val events = Channel<LocationsEvent>(Channel.BUFFERED)
    val eventFlow: Flow<LocationsEvent> = events.receiveAsFlow()

    /** Ordem otimista enquanto o utilizador arrasta; null = usar a da base de dados. */
    private val pendingOrder = MutableStateFlow<List<Long>?>(null)
    private var lastRemoved: Pair<SavedLocation, List<Long>>? = null

    private data class SearchState(val loading: Boolean, val results: List<PlaceSuggestion>, val error: String?)

    private val search: Flow<SearchState> = query
        .debounce(300)
        .map { it.trim() }
        .distinctUntilChanged()
        .flatMapLatest { q ->
            if (q.length < 2) {
                flowOf(SearchState(false, emptyList(), null))
            } else {
                flow {
                    emit(SearchState(true, emptyList(), null))
                    val result = suspendRunCatching { locationRepo.search(q) }
                    emit(
                        SearchState(
                            loading = false,
                            results = result.getOrDefault(emptyList()),
                            error = result.exceptionOrNull()?.let { (it as? WeatherError)?.message ?: "Erro na pesquisa." }
                                ?: if (result.getOrNull().isNullOrEmpty()) "Sem resultados para \"$q\"." else null,
                        ),
                    )
                }
            }
        }
        .onStart { emit(SearchState(false, emptyList(), null)) }

    private val ticker: Flow<Instant> = flow {
        while (true) {
            emit(Instant.now())
            delay(30_000)
        }
    }

    private val cards: Flow<List<LocationCardUi>> =
        combine(locationRepo.locations, pendingOrder, session.activeModel, settings.preferences) { a, b, c, d ->
            Quad(a, b, c, d)
        }
            .flatMapLatest { (locations, order, model, prefs) ->
                // A localização do dispositivo fica sempre em primeiro; as outras seguem a ordem pendente.
                val ordered = order?.let { ids ->
                    locations.sortedWith(
                        compareBy<SavedLocation>({ !it.isDeviceLocation }, { ids.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }),
                    )
                } ?: locations
                if (ordered.isEmpty()) {
                    flowOf(emptyList<LocationCardUi>())
                } else {
                    val fmt = UnitFormatter(prefs.temperatureUnit, prefs.windSpeedUnit)
                    combine(ordered.map { loc -> forecastRepo.observeCached(loc, model).map { loc to it } }) { it.toList() }
                        .combine(ticker) { pairs, now -> pairs.map { (loc, f) -> card(loc, f, fmt, now) } }
                }
            }

    val uiState: StateFlow<LocationsUiState> =
        combine(query, search, cards) { q, s, c ->
            LocationsUiState(
                query = q,
                isSearching = s.loading,
                results = s.results.map { it.toResultUi() },
                searchError = if (q.trim().length >= 2) s.error else null,
                locations = c,
                isLoading = false,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocationsUiState())

    init {
        // Preenche cartões sem cache (ex. localizações acabadas de adicionar).
        viewModelScope.launch {
            combine(locationRepo.locations, session.activeModel, ::Pair).collect { (locations, model) ->
                locations.forEach { loc ->
                    if (forecastRepo.observeCached(loc, model).first() == null) {
                        launch { suspendRunCatching { forecastRepo.refresh(loc, model) } }
                    }
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clearQuery() {
        query.value = ""
    }

    fun addPlace(place: PlaceSuggestion) {
        viewModelScope.launch {
            val id = locationRepo.add(place)
            query.value = ""
            session.requestLocation(id)
            events.send(LocationsEvent.Open(id))
        }
    }

    fun openLocation(id: Long) {
        session.requestLocation(id)
        viewModelScope.launch { events.send(LocationsEvent.Open(id)) }
    }

    fun remove(id: Long) {
        viewModelScope.launch {
            val all = locationRepo.locations.first()
            val target = all.firstOrNull { it.id == id } ?: return@launch
            lastRemoved = target to all.filter { !it.isDeviceLocation }.map { it.id }
            if (target.isDeviceLocation) locationRepo.removeDeviceLocation() else locationRepo.remove(id)
            events.send(LocationsEvent.Removed(target.name))
        }
    }

    /** Repõe a última localização removida na posição em que estava. */
    fun undoRemove() {
        val (location, previousOrder) = lastRemoved ?: return
        lastRemoved = null
        viewModelScope.launch {
            if (location.isDeviceLocation) {
                locationRepo.refreshDeviceLocation()
                return@launch
            }
            val newId = locationRepo.add(
                PlaceSuggestion(location.name, location.region, location.country, location.latitude, location.longitude, location.timeZone),
            )
            locationRepo.reorder(previousOrder.map { if (it == location.id) newId else it })
        }
    }

    /**
     * Chamado durante o arrasto (só reordena na UI): põe [fromId] no lugar de [toId].
     * Trabalha com ids e com a ordem pendente, para arrastos rápidos não usarem um estado antigo.
     */
    fun move(fromId: Long, toId: Long) {
        val current = (pendingOrder.value ?: uiState.value.locations.filter { !it.isDeviceLocation }.map { it.id })
            .toMutableList()
        val from = current.indexOf(fromId)
        val to = current.indexOf(toId)
        if (from < 0 || to < 0 || from == to) return
        current.add(to, current.removeAt(from))
        pendingOrder.value = current
    }

    /** Para acessibilidade: move uma posição para cima (-1) ou para baixo (+1) e grava. */
    fun moveBy(id: Long, delta: Int) {
        val current = uiState.value.locations.filter { !it.isDeviceLocation }.map { it.id }
        val index = current.indexOf(id)
        val neighbour = current.getOrNull(index + delta) ?: return
        move(id, neighbour)
        commitMove()
    }

    /** Chamado ao largar: grava a ordem. */
    fun commitMove() {
        val order = pendingOrder.value ?: return
        viewModelScope.launch {
            locationRepo.reorder(order)
            pendingOrder.value = null
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        viewModelScope.launch {
            if (!granted) {
                events.send(LocationsEvent.Message("Sem permissão de localização. Pode pesquisar uma localidade."))
                return@launch
            }
            val device = locationRepo.refreshDeviceLocation()
            if (device == null) events.send(LocationsEvent.Message("Não foi possível obter a localização atual."))
        }
    }

    private fun card(location: SavedLocation, forecast: Forecast?, fmt: UnitFormatter, now: Instant): LocationCardUi {
        val zone: ZoneId? = forecast?.timeZone ?: location.timeZone
        val localTime = zone?.let { TimeFormat.time(now, it) }
        val today = zone?.let { now.atZone(it).toLocalDate() }
        val day = forecast?.daily?.firstOrNull { it.date == today } ?: forecast?.daily?.firstOrNull()
        val cur = forecast?.current
        val temperature = cur?.let { fmt.temp(it.temperatureC) }
        val highLow = day?.let { "Máx.: ${fmt.temp(it.maxC)} Mín.: ${fmt.temp(it.minC)}" }
        val subtitle = if (location.isDeviceLocation) "A minha localização" else localTime ?: listOfNotNull(location.region, location.country).joinToString(", ")
        return LocationCardUi(
            id = location.id,
            name = location.name,
            subtitle = subtitle,
            localTime = localTime,
            condition = cur?.condition?.label,
            temperature = temperature,
            highLow = highLow,
            sky = cur?.let { skyKindOf(it.condition, it.isDay) } ?: skyKindOf(WeatherCondition.CLOUDY, true),
            isDeviceLocation = location.isDeviceLocation,
            contentDescription = listOfNotNull(location.name, subtitle, cur?.condition?.label, temperature, highLow)
                .joinToString(", "),
        )
    }

    private fun PlaceSuggestion.toResultUi() = PlaceResultUi(
        suggestion = this,
        title = name,
        subtitle = listOfNotNull(region?.takeIf { it != name }, country).joinToString(", "),
    )

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
