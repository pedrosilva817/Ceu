package pt.ceu.app.ui.main

data class MainUiState(
    val isLoading: Boolean = true,
    val pages: List<LocationPageUi> = emptyList(),
    val currentPage: Int = 0,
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
)
