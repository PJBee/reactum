package app.pjb.reactum.data.import

import android.net.Uri
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.prefs.ShareInMode

/**
 * Import entry point over [LibraryRepository.import].
 *
 * QUICK (picker): [nameOverride] null → repository resolves the original filename.
 * QUICK (share-receive): caller passes the date-based name as [nameOverride].
 * REVIEW: caller shows the unified editor sheet first and passes [nameOverride] + [tags].
 */
class ImageImporter(
    private val repository: LibraryRepository,
) {
    suspend fun importFrom(
        uris: List<Uri>,
        mode: ShareInMode,
        nameOverride: String? = null,
        tags: List<String> = emptyList(),
    ): List<Long> {
        val ids = repository.import(uris) { nameOverride }
        if (tags.isNotEmpty()) {
            ids.forEach { repository.setTags(it, tags) }
        }
        return ids
    }
}
