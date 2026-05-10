package app.pjb.reactum.source.api

data class SourceResult(
    val items: List<SourceImage>,
    val nextPage: Int? = null,
)
