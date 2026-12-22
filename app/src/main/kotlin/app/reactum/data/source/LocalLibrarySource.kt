package app.reactum.data.source

import android.net.Uri
import app.reactum.core.ImageMeta
import app.reactum.core.ImagePayload
import app.reactum.core.ImageSource
import app.reactum.core.SourceQuery
import app.reactum.data.LibraryRepository
import app.reactum.data.db.ImageEntityWithTags
import kotlinx.coroutines.flow.first

/** Platform adapter: Room-backed [ImageSource] for the local library. */
class LocalLibrarySource(
    private val repository: LibraryRepository,
) : ImageSource {
    override val sourceId: String = SOURCE_ID

    override suspend fun query(q: SourceQuery): List<ImageMeta> {
        val nameContains = q.nameContains
        val rows =
            if (nameContains != null) {
                repository.search(nameContains).first()
            } else {
                repository.observeLibrary().first()
            }
        // v1: tags AND semantics collapse to the single active tag (multi-tag deferred → IDEAS.md)
        val activeTag = q.tags.firstOrNull()
        val filtered = if (activeTag != null) rows.filter { activeTag in it.tags } else rows
        return filtered.take(q.limit).map { it.toMeta() }
    }

    override suspend fun resolve(refId: String): ImagePayload? =
        repository
            .getById(refId.toLongOrNull() ?: return null)
            ?.let { ImagePayload(refId = refId, mimeType = it.mimeType) }

    private fun ImageEntityWithTags.toMeta() =
        ImageMeta(
            refId = image.id.toString(),
            sourceId = sourceId,
            name = image.name,
            mimeType = image.mimeType,
            tags = tags,
            widthPx = image.widthPx,
            heightPx = image.heightPx,
        )

    companion object {
        const val SOURCE_ID = "local"

        fun fileUri(id: Long): Uri = Uri.parse("content://com.reactum.library/images/$id/file")
    }
}
