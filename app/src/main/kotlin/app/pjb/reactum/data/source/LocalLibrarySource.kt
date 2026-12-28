package app.pjb.reactum.data.source

import android.net.Uri
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.core.ImagePayload
import app.pjb.reactum.core.ImageSource
import app.pjb.reactum.core.LibraryProtocol
import app.pjb.reactum.core.SourceQuery
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.ImageEntityWithTags
import kotlinx.coroutines.flow.first

/** Platform adapter: Room-backed [ImageSource] for the local library. */
class LocalLibrarySource(
    private val repository: LibraryRepository,
) : ImageSource {
    override val sourceId: String = SOURCE_ID

    override suspend fun query(q: SourceQuery): List<ImageMeta> {
        val nameContains = q.nameContains
        // v1: tags AND semantics collapse to the single active tag (multi-tag deferred → IDEAS.md).
        // Membership routes through the repository: smart names hit the criteria query (GIF →
        // animated), manual names the junction query — criteria are never re-implemented here.
        val activeTag = q.tags.firstOrNull()
        val rows =
            when {
                activeTag != null -> repository.byTag(activeTag).first()
                nameContains != null -> repository.search(nameContains).first()
                else -> repository.observeLibrary().first()
            }
        val matched =
            if (activeTag != null && nameContains != null) {
                rows.filter { it.image.name.contains(nameContains, ignoreCase = true) }
            } else {
                rows
            }
        return matched.take(q.limit).map { it.toMeta() }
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

        fun fileUri(id: Long): Uri {
            val base = "content://${LibraryProtocol.AUTHORITY}/${LibraryProtocol.IMAGES_PATH}"
            return Uri.parse("$base/$id/${LibraryProtocol.FILE_SEGMENT}")
        }
    }
}
