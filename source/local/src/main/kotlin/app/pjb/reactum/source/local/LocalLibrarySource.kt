// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.local

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import app.pjb.reactum.lib.data.repository.ImageRepository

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
            items.filter { iwts ->
                iwts.image.displayName.contains(query, ignoreCase = true)
                    || iwts.tags.any { it.name.contains(query, ignoreCase = true) }
            }
        }
        return SourceResult(filtered.map { iwts ->
            SourceImage(
                sourceId = id,
                remoteId = iwts.image.fileName,
                previewUri = fileStore.providerUriFor(iwts.image.fileName),
                mimeType = iwts.image.mimeType,
                attribution = iwts.image.displayName,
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
