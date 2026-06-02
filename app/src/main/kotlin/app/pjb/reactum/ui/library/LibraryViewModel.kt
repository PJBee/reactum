// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.lib.compose.selection.SelectionState
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.source.api.ViewMode
import app.pjb.reactum.lib.data.repository.ImageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val repository: ImageRepository,
    private val prefs: app.pjb.reactum.lib.data.prefs.AppPrefs,
) : ViewModel() {

    private val _tagIds: StateFlow<Set<Long>> = prefs.lastTagFilter
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    val images: StateFlow<List<ImageWithTags>> = combine(
        repository.observeAll(),
        _tagIds,
    ) { images: List<ImageWithTags>, tagIds: Set<Long> ->
        when {
            tagIds.isEmpty() || SmartTag.ID_ALL in tagIds -> images
            SmartTag.ID_GIFS in tagIds -> images.filter { it.image.mimeType == "image/gif" }
            else -> images.filter { iwts -> iwts.tags.any { it.id in tagIds } }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tags: StateFlow<List<Tag>> = repository.observeTagsWithSmart()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val viewMode: StateFlow<ViewMode> = prefs.viewMode
        .stateIn(viewModelScope, SharingStarted.Lazily, ViewMode.Grid)

    val selectedTagIds: StateFlow<Set<Long>> = _tagIds

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selection: StateFlow<SelectionState> = object : StateFlow<SelectionState> {
        override val value: SelectionState
            get() = SelectionState(_selectedIds.value) { id -> toggleSelection(id) }
        override val replayCache: List<SelectionState>
            get() = listOf(value)
        override suspend fun collect(collector: kotlinx.coroutines.flow.FlowCollector<SelectionState>): Nothing {
            _selectedIds.map { ids -> SelectionState(ids) { id -> toggleSelection(id) } }
                .collect(collector)
            error("unreachable")
        }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch {
            prefs.setViewMode(mode)
        }
    }

    fun setSelectedTags(tagIds: Set<Long>) {
        viewModelScope.launch {
            prefs.setLastTagFilter(tagIds)
        }
    }

    fun reorder(from: Int, to: Int) {
        val currentImages = images.value
        if (from in currentImages.indices && to in currentImages.indices) {
            val image = currentImages[from].image
            viewModelScope.launch {
                repository.reorder(image.id, to)
            }
        }
    }

    fun bulkDelete(imageIds: Set<Long>) {
        if (_selectedIds.value.isEmpty()) return
        viewModelScope.launch {
            repository.bulkDelete(imageIds)
            _selectedIds.value = _selectedIds.value - imageIds
        }
    }

    fun bulkAddTag(tagId: Long) {
        if (_selectedIds.value.isNotEmpty()) {
            viewModelScope.launch {
                repository.bulkAddTag(_selectedIds.value, tagId)
            }
        }
    }

    private fun toggleSelection(id: Long) {
        val current = _selectedIds.value
        _selectedIds.value = if (id in current) {
            current - id
        } else {
            current + id
        }
    }
}
