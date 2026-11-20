package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel

data class MainUiState(
    val isLoading: Boolean = true,
    val pages: List<LocationPageUi> = emptyList(),
    val currentPage: Int = 0,
    val activeModel: WeatherModel? = null,
    /** Rótulo do chip do seletor: "Open-Meteo · ECMWF IFS" */
    val activeModelLabel: String = "",
    val sources: List<SourceOptionUi> = emptyList(),
) {
    /** Sem localizações: mostrar convite para permitir localização ou pesquisar. */
    val isEmpty: Boolean get() = !isLoading && pages.isEmpty()
    val currentLocationId: Long? get() = pages.getOrNull(currentPage)?.locationId
}

data class LocationPageUi(
    val locationId: Long,
    val name: String,
    val isDeviceLocation: Boolean,
    /** Null enquanto não houver previsão em cache para o modelo ativo. */
    val forecast: ForecastUi?,
    val isRefreshing: Boolean,
    val error: ErrorUi?,
)

data class ErrorUi(
    val message: String,
    val canRetry: Boolean,
    /** Alternativa sugerida (ex. Open-Meteo quando falta a chave da Windy). */
    val fallback: WeatherModel?,
)

data class SourceOptionUi(
    val source: ForecastSource,
    val name: String,
    val models: List<WeatherModel>,
    val enabled: Boolean,
    /** Explicação quando desativada. */
    val hint: String?,
)
