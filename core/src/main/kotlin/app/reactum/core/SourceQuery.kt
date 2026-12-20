package app.reactum.core

data class SourceQuery(
    val tags: List<String> = emptyList(), // AND semantics; v1 UI filters by a SINGLE active tag (multi-tag deferred → IDEAS.md)
    val nameContains: String? = null, // search
    val limit: Int = 200,
)