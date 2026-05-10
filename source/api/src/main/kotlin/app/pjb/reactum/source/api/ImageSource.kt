package app.pjb.reactum.source.api

import android.net.Uri

interface ImageSource {
    val id: String
    val displayName: String
    val iconRes: Int?
    val capabilities: Set<Capability>

    suspend fun search(query: String, page: Int = 0): SourceResult

    suspend fun browse(page: Int = 0): SourceResult = search("", page)

    suspend fun materialize(item: SourceImage): Uri
}
