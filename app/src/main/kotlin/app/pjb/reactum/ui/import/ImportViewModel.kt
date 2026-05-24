package app.pjb.reactum.ui.import

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ImportItem(
    val uri: String,
    val displayName: String,
    val tagIds: Set<Long>,
    val mimeType: String? = null,
)

class ImportViewModel(
    context: Context,
    private val repository: ImageRepository,
    private val fileStore: ImageFileStore,
    private val prefs: app.pjb.reactum.lib.data.prefs.AppPrefs,
    private val uris: List<String>,
) : ViewModel() {

    private val _items = mutableListOf<ImportItem>()
    val items: List<ImportItem> = _items

    private val _sameTagsForAll = MutableStateFlow(false)
    val sameTagsForAll: StateFlow<Boolean> = _sameTagsForAll.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val tags: StateFlow<List<Tag>> = prefs.defaultTagId
        .flatMapLatest { _ ->
            flow { emit(repository.getTags()) }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val tagsWithSmart: StateFlow<List<Tag>> = prefs.defaultTagId
        .flatMapLatest { _ ->
            flow { emit(repository.getTags()) }
        }
        .map { userTags -> listOf(SmartTag.ALL, SmartTag.GIFS) + userTags }
        .stateIn(viewModelScope, SharingStarted.Lazily, listOf(SmartTag.ALL, SmartTag.GIFS))

    init {
        for (uriStr in uris) {
            val uri = uriStr.toUri()
            val displayName = resolveDisplayName(context, uri)
            val mimeType = context.contentResolver.getType(uri)
            _items.add(
                ImportItem(
                    uri = uriStr,
                    displayName = displayName,
                    tagIds = emptySet(),
                    mimeType = mimeType,
                ),
            )
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        var name: String? = null
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getString(0)
                }
            }
        } catch (_: Exception) {
        }

        if (name.isNullOrEmpty()) {
            name = DocumentFile.fromSingleUri(context, uri)?.name
                ?: "image_${System.currentTimeMillis()}"
        }

        if (!name.contains('.')) {
            val mimeType = context.contentResolver.getType(uri)
            if (mimeType != null) {
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                if (!ext.isNullOrEmpty()) {
                    name = "$name.$ext"
                }
            }
        }

        return name
    }

    fun updateDisplayName(index: Int, displayName: String) {
        if (index in _items.indices) {
            _items[index] = _items[index].copy(displayName = displayName)
        }
    }

    fun updateTagIds(index: Int, tagIds: Set<Long>) {
        if (index in _items.indices) {
            _items[index] = _items[index].copy(tagIds = tagIds)
        }
    }

    fun setSameTagsForAll(same: Boolean) {
        _sameTagsForAll.value = same
    }

    fun getEffectiveTagIds(index: Int): Set<Long> {
        return if (_sameTagsForAll.value && _items.isNotEmpty()) {
            _items[0].tagIds
        } else {
            _items[index].tagIds
        }
    }

    suspend fun save() {
        for (item in _items) {
            val effectiveTagIds = if (_sameTagsForAll.value && _items.isNotEmpty()) {
                _items[0].tagIds
            } else {
                item.tagIds
            }
            repository.import(
                source = item.uri.toUri(),
                displayName = item.displayName,
                tagIds = effectiveTagIds,
            )
        }
    }
}

fun String.toUri(): android.net.Uri = android.net.Uri.parse(this)!!
