package app.pjb.reactum.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.data.ImportFailureKind
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.db.ImageEntityWithTags
import app.pjb.reactum.data.firstStorageFailureKind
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** One-shot import feedback event (Channel-delivered; consumed, never replayed). */
sealed interface ImportEvent {
    /** imported = rows landed; duplicates = byte-identical to an existing image; failed = per-entry
     * failures. [storageFailure] is the first storage-classified failure kind (null when none), so
     * the screen can replace the counts line with an actionable storage message (F-34). */
    data class Imported(
        val imported: Int,
        val duplicates: Int,
        val failed: Int,
        val storageFailure: ImportFailureKind? = null,
    ) : ImportEvent {
        /** A single successful image needs no snackbar: the grid update is the confirmation. */
        val isSilentSingleImport: Boolean
            get() = imported == 1 && duplicates == 0 && failed == 0 && storageFailure == null
    }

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

    private val activeTagFlow = MutableStateFlow<String?>(null)
    private val queryFlow = MutableStateFlow("")
    private val multiSelectFlow = MutableStateFlow(false)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())

    // Drag-aware working order (fix 2026-12-29, sideways oscillation): display-id order being
    // dragged, null when not dragging. While set, the grid renders [applyWorkingOrder] over the
    // Room chain — reorderable's onMove contract ("the list is updated before the callback
    // returns", README FAQ) is met synchronously, and Room order emissions cannot fight or
    // overwrite the drag mid-flight. The final order persists once on drag stop.
    private val dragWorkingOrder = MutableStateFlow<List<Long>?>(null)
    private var dragStartOrder: List<Long> = emptyList()

    // Full position-ASC list (for global reorder mapping when a filtered view is showing).
    // Eagerly, NOT WhileSubscribed: nothing ever collects this StateFlow — onDragStopped reads
    // .value on commit — and WhileSubscribed never launches its upstream without a subscriber,
    // leaving it permanently emptyList() (every reorder drag died in the global mapping,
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

    // Collapsed-search query: name substring filter layered over the tag view (blank = no filter).
    private val filteredImages: StateFlow<Pair<List<ImageEntityWithTags>, Pair<String, String?>>> =
        combine(tagViewImages, queryFlow, activeTagFlow) { images, query, tag ->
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
            dragWorkingOrder,
        ) { (images, queryTag), unifiedTags, multiSelect, selectedIds, workingOrder ->
            LibraryUiState(
                images = applyWorkingOrder(images, workingOrder),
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
                        outcome.failures.firstStorageFailureKind(),
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                importEvents.trySend(ImportEvent.Failed)
            }
        }
    }

    /** Drag start (handle `onDragStarted`): snapshot the current display order as the working order. */
    fun onDragStarted() {
        dragStartOrder = state.value.images.map { it.image.id }
        dragWorkingOrder.value = dragStartOrder
    }

    /**
     * reorderable's onMove callback — applied SYNCHRONOUSLY to the working order, no coroutine.
     * The README FAQ is explicit: the list must be updated before onMove returns ("do NOT wrap
     * the updateList call in `launch`"). The old fire-and-forget DB write let consecutive
     * crossings compute against stale order and each whole-list write erased the previous one —
     * tiles jumped between two positions while held (owner report 2026-12-29, sideways grid
     * drags). Persistence happens once, on drag stop.
     */
    fun onMove(
        from: Int,
        to: Int,
    ) {
        dragWorkingOrder.update { order -> order?.let { movedOrder(it, from, to) } }
    }

    /** Drag stop (end/cancel/dispose — the library calls `onDragStopped` on all three): persist once, then release. */
    fun onDragStopped() {
        val displayIds = dragWorkingOrder.value ?: return
        val fullIds = fullImages.value.map { it.image.id }
        // No-op drags (unchanged display order, filtered or not) splice back to the same
        // global order → nothing to commit.
        val newOrder = applyDisplayOrder(displayIds, dragStartOrder.firstOrNull(), fullIds)
        if (newOrder == fullIds) {
            dragWorkingOrder.value = null
            return
        }
        viewModelScope.launch {
            repository.reorder(newOrder)
            // Hold the working order until Room re-emits the committed order, so the grid never
            // snaps back to the pre-drag order between commit and emission (Reorderable #88).
            // The release is guarded: a newer drag that already replaced the working order
            // keeps its own.
            withTimeoutOrNull(DRAG_COMMIT_SETTLE_MS) {
                fullImages.first { it.map { row -> row.image.id } == newOrder }
            }
            if (dragWorkingOrder.value == displayIds) {
                dragWorkingOrder.value = null
            }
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
        /** Cap on waiting for Room to reflect a committed drag order before releasing the
         * working order: far above typical commit+re-emit latency; only bounds the hold if the
         * write was lost (the grid then falls back to the Room order). */
        internal const val DRAG_COMMIT_SETTLE_MS = 5_000L

        /** Applies one reorder crossing to an id order; same-index/out-of-range is a no-op
         * (stale crossing callbacks from a since-changed list must not crash). */
        internal fun movedOrder(
            order: List<Long>,
            from: Int,
            to: Int,
        ): List<Long> {
            if (from == to || from !in order.indices || to !in order.indices) return order
            return order.toMutableList().apply { add(to, removeAt(from)) }
        }

        /**
         * Maps a finished drag's display order onto the ONE global id order.
         * Ungfiltered view (displayIds == fullIds) → identity. Filtered view → splice the
         * reordered subset back at [anchorId]'s global position (the pre-drag display order's
         * first member — the same anchor rule as the old single-move mapping).
         */
        internal fun applyDisplayOrder(
            displayIds: List<Long>,
            anchorId: Long?,
            fullIds: List<Long>,
        ): List<Long> {
            if (displayIds == fullIds) return displayIds
            val firstIdx = fullIds.indexOf(anchorId).coerceAtLeast(0)
            val subset = displayIds.toSet()
            val rest = fullIds.filterNot { it in subset }
            return rest.subList(0, firstIdx) + displayIds + rest.subList(firstIdx, rest.size)
        }

        /**
         * Renders the Room list under the drag working order: the working order wins for
         * ordering (gating Room order emissions mid-drag), items imported during the drag (not
         * in the snapshot) stay appended, items deleted mid-drag drop out.
         */
        internal fun applyWorkingOrder(
            images: List<ImageEntityWithTags>,
            workingOrder: List<Long>?,
        ): List<ImageEntityWithTags> {
            if (workingOrder == null) return images
            val byId = images.associateBy { it.image.id }
            val working = workingOrder.toSet()
            return workingOrder.mapNotNull { byId[it] } + images.filter { it.image.id !in working }
        }
    }
}
