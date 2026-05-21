package app.pjb.reactum.lib.compose.model

data class ImageUiModel(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val sortOrder: Int,
    val tags: List<TagUiModel>,
)
