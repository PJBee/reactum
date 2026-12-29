package app.pjb.reactum.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.db.ImageEntityWithTags
import app.pjb.reactum.data.import.ImageImporter
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.ui.REPLAY_CACHE_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One-shot import feedback event (Channel-delivered; consumed, never replayed). */
sealed interface ImportEvent {
    /** imported = rows landed; duplicates = byte-identical to an existing image; failed = per-entry failures. */
    data class Imported(
        val imported: Int,
        val duplicates: Int,
        val failed: Int,
    ) : ImportEvent

    /** Cap rejection / dead URI / I/O — surfaced as the failure Snackbar. */
    data object Failed : ImportEvent
}

data class LibraryUiState(
    val images: List<ImageEntityWithTags> = emptyList(),
    val tags: List<UnifiedTag> = emptyList(),
    val activeTag: String? = null,
    val query: String = "",
    val multiSelect: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val loading: Boolean = true,
)

@Suppress("TooManyFunctions") // one handler per UI event/state transition; splitting scatters state ownership
class LibraryViewModel(
    private val repository: LibraryRepository,
    private val importer: ImageImporter,
) : ViewModel() {
    /** In-process preview source (design call 2): DAO-backed, no ContentProvider in v1. */
    val previewSource =
        app.pjb.reactum.data.source
            .LocalLibrarySource(repository)

    // Preview drawer chip names (per-smart-tag visibility, settled spec 2026-12-27): the
    // keyboard-surface listing — smart tags hidden from the keyboard drop out here, while
    // `state.tags` (the filter bar) keeps showing them. Same flow SettingsViewModel uses,
    // so both hosts behave identically.
    val previewTags: StateFlow<List<String>> =
        repository
            .observeKeyboardVisibleTagNames()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(REPLAY_CACHE_MS), emptyList())

    private val queryFlow = MutableStateFlow("")
    private val activeTagFlow = MutableStateFlow<String?>(null)
    private val multiSelectFlow = MutableStateFlow(false)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())

    // Full position-ASC list (for global reorder mapping when a filtered view is showing).
    // Eagerly, NOT WhileSubscribed: nothing ever collects this StateFlow — onReordered reads
    // .value on drag — and WhileSubscribed never launches its upstream without a subscriber,
    // leaving it permanently emptyList() (every reorder drag died in reorderedFullIds,
    // 2026-12-29 FATAL). The unfiltered tag branch below reuses it, so the library table is
    // still queried once.
    private val fullImages: StateFlow<List<ImageEntityWithTags>> =
        repository.observeLibrary().stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            emptyList(),
        )

    // v1: tag views reuse the ONE global order (§5/§9). repository.byTag routes smart names to
    // the criteria query (GIF → animated) and manual names to the junction query — the grid
    // never re-implements membership, so smart and manual filters stay consistent with the API.
    private val tagViewImages: StateFlow<List<ImageEntityWithTags>> =
        activeTagFlow
            .flatMapLatest { tag ->
                if (tag != null) repository.byTag(tag) else fullImages
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(REPLAY_CACHE_MS),
                emptyList(),
            )

    private val filteredImages: StateFlow<Pair<List<ImageEntityWithTags>, Pair<String, String?>>> =
        combine(
            tagViewImages,
            queryFlow,
            activeTagFlow,
        ) { images: List<ImageEntityWithTags>, query: String, tag: String? ->
            val filtered =
                if (query.isBlank()) images else images.filter { it.image.name.contains(query, ignoreCase = true) }
            filtered to (query to tag)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(REPLAY_CACHE_MS),
            emptyList<ImageEntityWithTags>() to ("" to null),
        )

    val state: StateFlow<LibraryUiState> =
        combine(
            filteredImages,
            repository.observeAllTagsUnified(),
            multiSelectFlow,
            selectedIdsFlow,
        ) { (images, queryTag), unifiedTags, multiSelect, selectedIds ->
            LibraryUiState(
                images = images,
                tags = unifiedTags,
                activeTag = queryTag.second,
                query = queryTag.first,
                multiSelect = multiSelect,
                selectedIds = selectedIds,
                loading = false,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(REPLAY_CACHE_MS), LibraryUiState())

    /**
     * One-shot import feedback events for the Snackbar (critique F3 + review fixes):
     * a Channel (not a StateFlow) so each failure is delivered exactly once — no
     * dropped second failure while a snackbar is showing, no stale replay when the
     * screen returns. BUFFERED capacity (64): a snackbar queue deeper than that is
     * unreachable in practice (one picker callback per import).
     */
    private val importEvents = Channel<ImportEvent>(Channel.BUFFERED)

    /** Collected by the screen; receives are consumed (never replayed). */
    val importFeedback: Flow<ImportEvent> = importEvents.receiveAsFlow()

    /**
     * Picker result (QUICK mode, spec §9): import immediately with original filenames.
     * Broad-catch suppression: UI boundary — every import failure mode (cap rejection,
     * dead URI, I/O) is surfaced as a Snackbar event here; none may crash the screen.
     * CancellationException is rethrown first: coroutine control flow, not a failure.
     */
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    fun onPicked(uris: List<Uri>) {
        viewModelScope.launch {
            try {
                val outcome = importer.importFrom(uris, ShareInMode.QUICK)
                importEvents.trySend(
                    ImportEvent.Imported(
                        outcome.importedIds.size,
                        outcome.duplicatesSkipped,
                        outcome.failures.size,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                importEvents.trySend(ImportEvent.Failed)
            }
        }
    }

    /** Drag-drop in the grid: maps view indices onto the ONE global order and persists. */
    fun onReordered(
        from: Int,
        to: Int,
    ) {
        val fullIds = fullImages.value.map { it.image.id }
        val displayIds = state.value.images.map { it.image.id }
        val newOrder = reorderedFullIds(from, to, fullIds, displayIds)
        viewModelScope.launch { repository.reorder(newOrder) }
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

    /** Long-press enters multi-select with the pressed image selected (spec §9, v1: DELETE only). */
    fun onImageLongPress(id: Long) {
        multiSelectFlow.value = true
        toggleSelection(id)
    }

    fun bulkDelete() {
        val ids = selectedIdsFlow.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.delete(ids)
            exitMultiSelect()
        }
    }

    fun clearEditing() {
        _editingId.value = null
    }

    /** Survives sheet dismissal: mutations run on viewModelScope, not the sheet's scope. */
    fun saveEdit(
        id: Long,
        name: String,
        tags: List<String>,
    ) {
        viewModelScope.launch {
            val current = repository.getById(id) ?: return@launch
            repository.rename(id, name.ifBlank { current.name })
            repository.setTags(id, tags.filter(String::isNotEmpty))
        }
    }

    fun deleteImage(id: Long) {
        viewModelScope.launch { repository.delete(listOf(id)) }
    }

    fun toggleSelection(id: Long) {
        selectedIdsFlow.update { current -> if (id in current) current - id else current + id }
    }

    fun exitMultiSelect() {
        multiSelectFlow.value = false
        selectedIdsFlow.value = emptySet()
    }

    companion object {
        /**
         * Maps a drag (view indices) onto the global id order.
         * Ungfiltered view → plain move. Filtered view → move within the subset, then splice
         * the reordered subset back at the first subset member's global position.
         */
        internal fun reorderedFullIds(
            from: Int,
            to: Int,
            fullIds: List<Long>,
            displayIds: List<Long>,
        ): List<Long> {
            val display = displayIds.toMutableList()
            val moved = display.removeAt(from)
            display.add(to, moved)
            if (displayIds == fullIds) return display
            val firstIdx = fullIds.indexOf(displayIds.first())
            val subset = displayIds.toSet()
            val rest = fullIds.filterNot { it in subset }
            return rest.subList(0, firstIdx) + display + rest.subList(firstIdx, rest.size)
        }
    }
}
