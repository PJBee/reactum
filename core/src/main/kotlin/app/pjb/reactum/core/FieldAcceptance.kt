package app.pjb.reactum.core

/** Whether a target field's declared `contentMimeTypes` accept images. */
sealed interface FieldAcceptance {
    data object Accepts : FieldAcceptance

    data object Rejects : FieldAcceptance

    data object Unknown : FieldAcceptance
}

/**
 * Empty list → [FieldAcceptance.Unknown]; any entry matching the image wildcard MIME
 * or an image-subtype MIME (case-insensitive) → [FieldAcceptance.Accepts]; else [FieldAcceptance.Rejects].
 */
fun mimeAcceptsImages(contentMimeTypes: List<String>): FieldAcceptance {
    if (contentMimeTypes.isEmpty()) return FieldAcceptance.Unknown
    return if (contentMimeTypes.any { it.isImageMime() }) {
        FieldAcceptance.Accepts
    } else {
        FieldAcceptance.Rejects
    }
}

private const val IMAGE_PREFIX = "image/"

private fun String.isImageMime(): Boolean {
    val lower = lowercase()
    return lower == "image/*" || (lower.startsWith(IMAGE_PREFIX) && lower.length > IMAGE_PREFIX.length)
}
