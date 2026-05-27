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
    val imageReplaced: Boolean = false,
)

class ImportViewModel(
    private val context: Context,
    private val repository: ImageRepository,
    private val fileStore: ImageFileStore,
    private val prefs: app.pjb.reactum.lib.data.prefs.AppPrefs,
    private val uris: List<String>,
) : ViewModel() {

    private val _items = MutableStateFlow<List<ImportItem>>(emptyList())
    val items: StateFlow<List<ImportItem>> = _items.asStateFlow()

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
        .map { userTags -> listOf(SmartTag.ALL.tag, SmartTag.GIFS.tag) + userTags }
        .stateIn(viewModelScope, SharingStarted.Lazily, listOf(SmartTag.ALL.tag, SmartTag.GIFS.tag))

    init {
        val initialItems = if (uris.isEmpty()) {
            listOf(
                ImportItem(
                    uri = "",
                    displayName = "",
                    tagIds = emptySet(),
                    mimeType = null,
                ),
            )
        } else {
            uris.map { uriStr ->
                val uri = uriStr.toUri()
                val displayName = resolveDisplayName(context, uri)
                val mimeType = context.contentResolver.getType(uri)
                ImportItem(
                    uri = uriStr,
                    displayName = displayName,
                    tagIds = emptySet(),
                    mimeType = mimeType,
                )
            }
        }
        _items.value = initialItems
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
        val current = _items.value
        if (index in current.indices) {
            _items.value = current.toMutableList().apply { this[index] = current[index].copy(displayName = displayName) }
        }
    }

    fun updateTagIds(index: Int, tagIds: Set<Long>) {
        val current = _items.value
        if (index in current.indices) {
            _items.value = current.toMutableList().apply { this[index] = current[index].copy(tagIds = tagIds) }
        }
    }

    fun setSameTagsForAll(same: Boolean) {
        _sameTagsForAll.value = same
    }

    fun reset(uris: List<String>) {
        _items.value = if (uris.isEmpty()) {
            listOf(
                ImportItem(
                    uri = "",
                    displayName = "",
                    tagIds = emptySet(),
                    mimeType = null,
                ),
            )
        } else {
            uris.map { uriStr ->
                val uri = uriStr.toUri()
                val displayName = resolveDisplayName(context, uri)
                val mimeType = context.contentResolver.getType(uri)
                ImportItem(
                    uri = uriStr,
                    displayName = displayName,
                    tagIds = emptySet(),
                    mimeType = mimeType,
                )
            }
        }
        _sameTagsForAll.value = false
    }

    fun getEffectiveTagIds(index: Int): Set<Long> {
        val current = _items.value
        return if (_sameTagsForAll.value && current.isNotEmpty()) {
            current[0].tagIds
        } else {
            current[index].tagIds
        }
    }

    fun getSmartTagSuggestions(index: Int): Set<Long> {
        val current = _items.value
        if (index !in current.indices) return emptySet()
        val mimeType = current[index].mimeType
        return SmartTag.definitions
            .filter { it.matches(mimeType) }
            .map { it.tag.id }
            .toSet()
    }

    fun replaceImage(index: Int, uri: String) {
        val current = _items.value
        if (index in current.indices) {
            val newUri = uri.toUri()
            val mimeType = context.contentResolver.getType(newUri)
            _items.value = current.toMutableList().apply {
                this[index] = current[index].copy(uri = uri, imageReplaced = true, mimeType = mimeType)
            }
        }
    }

    suspend fun save() {
        val current = _items.value
        current.forEachIndexed { index, item ->
            val userTagIds = if (_sameTagsForAll.value && current.isNotEmpty()) {
                current[0].tagIds
            } else {
                item.tagIds
            }
            val effectiveTagIds = userTagIds + getSmartTagSuggestions(index)
            repository.import(
                source = item.uri.toUri(),
                displayName = item.displayName,
                tagIds = effectiveTagIds,
            )
        }
    }
}

fun String.toUri(): android.net.Uri = android.net.Uri.parse(this)!!
