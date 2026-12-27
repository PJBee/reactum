package app.pjb.reactum.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.prefs.AppSettings
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.data.source.LocalLibrarySource
import app.pjb.reactum.ui.REPLAY_CACHE_MS
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: SettingsRepository,
    libraryRepository: LibraryRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repository.settings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(REPLAY_CACHE_MS), AppSettings())

    /** Preview source for the Settings-hosted drawer (same DAO-backed source as Library's). */
    val previewSource: LocalLibrarySource = LocalLibrarySource(libraryRepository)

    /** Preview chip names for the Settings-hosted drawer — same rule as Library's chips
     *  (unified listing, empty smart tags excluded, name-based KeyboardPanel contract). */
    val previewTags: StateFlow<List<String>> =
        libraryRepository
            .observeAllTagsUnified()
            .map { tags: List<UnifiedTag> -> tags.map { it.name } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(REPLAY_CACHE_MS), emptyList())

    fun setTheme(theme: ThemeMode) = viewModelScope.launch { repository.setTheme(theme) }

    fun setWallpaperColors(enabled: Boolean) = viewModelScope.launch { repository.setWallpaperColors(enabled) }

    fun setShareInMode(mode: ShareInMode) = viewModelScope.launch { repository.setShareInMode(mode) }

    fun setGridColumns(columns: Int) = viewModelScope.launch { repository.setGridColumns(columns) }

    fun setKeyboardHeightStep(step: Int) = viewModelScope.launch { repository.setKeyboardHeightStep(step) }

    fun setSeedDemo(seeded: Boolean) = viewModelScope.launch { repository.setSeededImages(seeded) }

    /** Preview-drawer expand/collapse: persisted in the SAME DataStore key as Library's, so
     *  the drawer's state is shared across both screens (expand on Settings → Library opens
     *  expanded, and vice versa). */
    fun setPreviewExpanded(expanded: Boolean) = viewModelScope.launch { repository.setPreviewExpanded(expanded) }
}
