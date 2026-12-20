package app.reactum.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reactum.data.LibraryRepository
import app.reactum.data.import.ImageImporter
import app.reactum.data.prefs.ShareInMode
import app.reactum.data.db.ImageEntityWithTags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val images: List<ImageEntityWithTags> = emptyList(),
    val tags: List<String> = emptyList(),
    val activeTag: String? = null,
    val query: String = "",
    val multiSelect: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val loading: Boolean = true,
)

class LibraryViewModel(
    private val repository: LibraryRepository,
    private val importer: ImageImporter,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val activeTagFlow = MutableStateFlow<String?>(null)
    private val multiSelectFlow = MutableStateFlow(false)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())

    // v1: in-memory filter over the position-ASC stream (single global order, tag views reuse it — §5/§9)
    private val filteredImages: StateFlow<Pair<List<ImageEntityWithTags>, Pair<String, String?>>> =
        combine(
            repository.observeLibrary(),
            queryFlow,
            activeTagFlow,
        ) { library: List<ImageEntityWithTags>, query: String, tag: String? ->
            val base = if (tag != null) library.filter { tag in it.tags } else library
            val images = if (query.isBlank()) base else base.filter { it.image.name.contains(query, ignoreCase = true) }
            images to (query to tag)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList<ImageEntityWithTags>() to ("" to null),
        )

    val state: StateFlow<LibraryUiState> = combine(
        filteredImages,
        repository.observeTags(),
        multiSelectFlow,
        selectedIdsFlow,
    ) { (images, queryTag), tags, multiSelect, selectedIds ->
        LibraryUiState(
            images = images,
            tags = tags.map { it.name },
            activeTag = queryTag.second,
            query = queryTag.first,
            multiSelect = multiSelect,
            selectedIds = selectedIds,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    /** Picker result (QUICK mode, spec §9): import immediately with original filenames. */
    fun onPicked(uris: List<Uri>) {
        viewModelScope.launch {
            importer.importFrom(uris, ShareInMode.QUICK)
        }
    }

    fun onSearch(query: String) {
        queryFlow.value = query
    }

    fun onTagSelected(tag: String?) {
        activeTagFlow.value = tag
    }

    private val _editingId = MutableStateFlow<Long?>(null)
    val editingId: StateFlow<Long?> = _editingId

    fun onImageTap(id: Long) {
        if (multiSelectFlow.value) toggleSelection(id) else _editingId.value = id
    }

    fun clearEditing() {
        _editingId.value = null
    }

    fun enterMultiSelect() {
        multiSelectFlow.value = true
    }

    fun toggleSelection(id: Long) {
        selectedIdsFlow.update { current -> if (id in current) current - id else current + id }
    }

    fun exitMultiSelect() {
        multiSelectFlow.value = false
        selectedIdsFlow.value = emptySet()
    }
}