// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.ui.mapping.toUiModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TagViewModel(
    private val repository: ImageRepository,
) : ViewModel() {

    val tags: StateFlow<List<TagUiModel>> = repository.observeTagsWithImageCount()
        .map { it.map { row -> row.toUiModel() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val smartTags: StateFlow<List<TagUiModel>> = repository.observeAll()
        .map { images ->
            SmartTag.definitions.map { definition ->
                val count = images.count { definition.matches(it.image.mimeType) }
                definition.tag.toUiModel().copy(imageCount = count)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    suspend fun create(name: String): Long {
        return repository.insertTag(name)
    }

    suspend fun rename(tagId: Long, newName: String) {
        if (tagId < 0) return
        repository.renameTag(tagId, newName)
    }

    suspend fun delete(tagId: Long) {
        if (tagId < 0) return
        repository.deleteTag(tagId)
    }

    fun createAsync(name: String) {
        viewModelScope.launch { create(name) }
    }

    fun renameAsync(tagId: Long, newName: String) {
        viewModelScope.launch { rename(tagId, newName) }
    }

    fun deleteAsync(tagId: Long) {
        viewModelScope.launch { delete(tagId) }
    }
}
