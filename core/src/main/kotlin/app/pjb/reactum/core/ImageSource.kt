package app.pjb.reactum.core

/** Platform-neutral image source plug-in contract. No `android.*` types here, ever. */
interface ImageSource {
    /** Opaque, stable, unique string ID. Never parsed for platform meaning. */
    val sourceId: String

    /** List images matching a platform-neutral query. */
    suspend fun query(q: SourceQuery): List<ImageMeta>

    /** Resolve a source-local reference to displayable bytes (platform adapter maps it to a Uri later). */
    suspend fun resolve(refId: String): ImagePayload?
}
