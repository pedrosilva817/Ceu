package pt.ceu.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pt.ceu.app.domain.model.ThemePreference
import pt.ceu.app.domain.repository.SettingsRepository

/** App-wide state at Activity level (for now, only the theme). */
@HiltViewModel
class AppViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val theme: StateFlow<ThemePreference> = settings.preferences
        .map { it.theme }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemePreference.DARK)
}
