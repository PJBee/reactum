package app.pjb.reactum.core

/** Max rows a library query returns when the caller omits a limit (shared with the IME's ImageLibrary). */
const val DEFAULT_QUERY_LIMIT = 200

data class SourceQuery(
    val tags: List<String> = emptyList(), // AND semantics; v1 filters by one active tag (multi-tag → IDEAS.md)
    val nameContains: String? = null, // search
    val limit: Int = DEFAULT_QUERY_LIMIT,
)
