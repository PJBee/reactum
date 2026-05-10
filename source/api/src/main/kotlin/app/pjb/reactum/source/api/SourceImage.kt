package app.pjb.reactum.source.api

import android.net.Uri

data class SourceImage(
    val sourceId: String,
    val remoteId: String,
    val previewUri: Uri,
    val mimeType: String,
    val attribution: String? = null,
)
