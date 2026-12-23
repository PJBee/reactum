package app.pjb.reactum.core

data class ImageMeta(
    val refId: String, // opaque; maps to provider row id / image id
    val sourceId: String,
    val name: String,
    val mimeType: String, // e.g. "image/png", "image/gif", animated "image/webp" — animation INCLUDED in v1
    val tags: List<String>,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
)
