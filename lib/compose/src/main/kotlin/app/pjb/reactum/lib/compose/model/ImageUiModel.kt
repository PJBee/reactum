package app.pjb.reactum.lib.compose.model

import android.net.Uri

data class ImageUiModel(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val sortOrder: Int,
    val tags: List<TagUiModel>,
    val previewUri: Uri? = null,
)
