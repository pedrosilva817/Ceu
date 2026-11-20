package pt.ceu.app.ui.common

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import pt.ceu.app.domain.model.WeatherModel
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.SettingsRepository

/**
 * Estado partilhado entre ecrãs durante a sessão:
 * - o modelo ativo (escolhido no seletor do ecrã principal; por defeito, o das Definições);
 * - um pedido para mostrar uma localização (ex. toque num cartão da lista de Localizações).
 */
@Singleton
class SessionStore @Inject constructor(
    settings: SettingsRepository,
    private val registry: ProviderRegistry,
) {
    private val selectedModel = MutableStateFlow<WeatherModel?>(null)

    val activeModel: Flow<WeatherModel> =
        combine(selectedModel, settings.preferences) { selected, prefs ->
            selected ?: registry.model(prefs.defaultSource, prefs.defaultModelId)
        }.distinctUntilChanged()

    fun selectModel(model: WeatherModel) {
        selectedModel.value = model
    }

    private val _requestedLocationId = MutableStateFlow<Long?>(null)
    val requestedLocationId: StateFlow<Long?> = _requestedLocationId.asStateFlow()

    fun requestLocation(id: Long) {
        _requestedLocationId.value = id
    }

    fun consumeLocationRequest() {
        _requestedLocationId.value = null
    }
}
