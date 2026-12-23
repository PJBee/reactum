package app.pjb.reactum.data

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StoredImage(
    val relPath: String,
    val mimeType: String,
    val widthPx: Int?,
    val heightPx: Int?,
    val sizeBytes: Long,
)

/** Copies picked bytes into app-private storage (`filesDir/images/<uuid>.<ext>`); source file never touched. */
class ImageStorage(
    private val context: Context,
) {
    suspend fun copyIn(uri: Uri): StoredImage =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, IMAGES_DIR).apply { mkdirs() }
            val mimeType = context.contentResolver.getType(uri) ?: MIME_FALLBACK
            val target = File(dir, "${UUID.randomUUID()}.${mimeType.extension()}")
            val sizeBytes =
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: throw java.io.FileNotFoundException("Cannot open $uri")
            val (widthPx, heightPx) = dimensions(uri)
            StoredImage("$IMAGES_DIR/${target.name}", mimeType, widthPx, heightPx, sizeBytes)
        }

    suspend fun delete(relPath: String): Unit =
        withContext(Dispatchers.IO) {
            File(context.filesDir, relPath).delete()
        }

    private fun dimensions(uri: Uri): Pair<Int?, Int?> =
        runCatching {
            ImageDecoder
                .decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri))
                .let { drawable -> drawable.intrinsicWidth to drawable.intrinsicHeight }
        }.getOrDefault(null to null)

    private companion object {
        const val IMAGES_DIR = "images"
        const val MIME_FALLBACK = "application/octet-stream"
    }
}

private fun String.extension(): String =
    when (this) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        else -> "bin"
    }
