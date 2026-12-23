package app.pjb.reactum.core

data class SourceQuery(
    val tags: List<String> = emptyList(), // AND semantics; v1 filters by one active tag (multi-tag → IDEAS.md)
    val nameContains: String? = null, // search
    val limit: Int = 200,
)
