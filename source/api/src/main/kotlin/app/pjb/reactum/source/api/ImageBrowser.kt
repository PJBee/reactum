package app.pjb.reactum.source.api

import kotlinx.coroutines.flow.Flow

interface ImageBrowser {
    fun getImages(): Flow<List<SourceImage>>
}
