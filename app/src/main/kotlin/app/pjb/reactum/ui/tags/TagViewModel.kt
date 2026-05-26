package app.pjb.reactum.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.repository.ImageRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TagViewModel(
    private val repository: ImageRepository,
) : ViewModel() {

    val tags: StateFlow<List<Tag>> = repository.observeTags()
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

    fun deleteAsync(tagId: Long) {
        viewModelScope.launch { delete(tagId) }
    }
}
