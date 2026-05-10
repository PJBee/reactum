package app.pjb.reactum.source.local

import android.net.Uri
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.repository.application
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.Capability
import app.pjb.reactum.source.api.ImageSource
import app.pjb.reactum.source.api.SourceImage
import app.pjb.reactum.source.api.SourceResult

class LocalLibrarySource(
    private val repo: ImageRepository,
    private val fileStore: ImageFileStore,
) : ImageSource {

    override val id: String = "local"
    override val displayName: String = "Library"
    override val iconRes: Int? = null
    override val capabilities: Set<Capability> = setOf(Capability.BROWSE, Capability.SHOW_TAG_FILTER)

    override suspend fun search(query: String, page: Int): SourceResult {
        val items = repo.observeAll().first()
        val filtered = if (query.isBlank()) {
            items
        } else {
            items.filter { imageWithTags ->
                imageWithTags.image.displayName.contains(query, ignoreCase = true)
                    || imageWithTags.tags.any { it.name.contains(query, ignoreCase = true) }
            }
        }
        return SourceResult(filtered.map { imageWithTags ->
            SourceImage(
                sourceId = id,
                remoteId = imageWithTags.image.fileName,
                previewUri = fileStore.providerUriFor(imageWithTags.image.fileName),
                mimeType = imageWithTags.image.mimeType,
                attribution = imageWithTags.image.displayName,
            )
        }, nextPage = null)
    }

    override suspend fun browse(page: Int): SourceResult {
        return search("", page)
    }

    override suspend fun materialize(item: SourceImage): Uri {
        return fileStore.providerUriFor(item.remoteId)
    }
}
