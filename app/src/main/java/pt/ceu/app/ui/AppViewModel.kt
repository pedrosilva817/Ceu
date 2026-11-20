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

/** Estado global da app ao nível da Activity (por agora, só o tema). */
@HiltViewModel
class AppViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val theme: StateFlow<ThemePreference> = settings.preferences
        .map { it.theme }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemePreference.DARK)
}
