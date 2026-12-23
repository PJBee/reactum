package app.pjb.reactum.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.data.prefs.AppSettings
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.ui.REPLAY_CACHE_MS
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val imeEnabled: () -> Boolean,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repository.settings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(REPLAY_CACHE_MS), AppSettings())

    /** Whether Reactum is among the enabled input methods (settings-critique F4). */
    fun keyboardEnabled(): Boolean = imeEnabled()

    fun setTheme(theme: ThemeMode) = viewModelScope.launch { repository.setTheme(theme) }

    fun setShareInMode(mode: ShareInMode) = viewModelScope.launch { repository.setShareInMode(mode) }

    fun setGridColumns(columns: Int) = viewModelScope.launch { repository.setGridColumns(columns) }

    fun setSeedDemo(seeded: Boolean) = viewModelScope.launch { repository.setSeededImages(seeded) }
}
