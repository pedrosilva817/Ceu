package pt.ceu.app.ui.main

import pt.ceu.app.domain.model.ForecastSource
import pt.ceu.app.domain.model.WeatherModel

data class MainUiState(
    val isLoading: Boolean = true,
    val pages: List<LocationPageUi> = emptyList(),
    val currentPage: Int = 0,
    val activeModel: WeatherModel? = null,
    /** Picker chip label: "Open-Meteo Combinado" */
    val activeModelLabel: String = "",
    val sources: List<SourceOptionUi> = emptyList(),
) {
    /** No locations: show an invitation to allow location access or search. */
    val isEmpty: Boolean get() = !isLoading && pages.isEmpty()
    val currentLocationId: Long? get() = pages.getOrNull(currentPage)?.locationId
}

data class LocationPageUi(
    val locationId: Long,
    val name: String,
    val isDeviceLocation: Boolean,
    /** Null while there is no cached forecast for the active model. */
    val forecast: ForecastUi?,
    val isRefreshing: Boolean,
    val error: ErrorUi?,
)

data class ErrorUi(
    val message: String,
    val canRetry: Boolean,
    /** Suggested alternative (e.g. Open-Meteo when the Windy key is missing). */
    val fallback: WeatherModel?,
)

data class SourceOptionUi(
    val source: ForecastSource,
    val name: String,
    val models: List<WeatherModel>,
    val enabled: Boolean,
    /** Explanation when disabled. */
    val hint: String?,
)
