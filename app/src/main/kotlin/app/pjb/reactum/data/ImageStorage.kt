package app.pjb.reactum.data

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.UUID

data class StoredImage(
    val relPath: String,
    val mimeType: String,
    val widthPx: Int?,
    val heightPx: Int?,
    val sizeBytes: Long,
    val isAnimated: Boolean,
    /** SHA-256 hex (lowercase) of the copied bytes: dedupe key for imports, integrity field for backups. */
    val contentHash: String,
)

/** Thrown when an import exceeds a configured cap (byte size or decoded pixel count). */
class ImportRejectedException(
    message: String,
) : Exception(message)

/** Copies picked bytes into app-private storage (`filesDir/images/<uuid>.<ext>`); source file never touched. */
class ImageStorage(
    private val context: Context,
    private val maxImportBytes: Long = DEFAULT_MAX_IMPORT_BYTES,
    private val maxDecodePixels: Long = DEFAULT_MAX_DECODE_PIXELS,
) {
    suspend fun copyIn(uri: Uri): StoredImage =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, IMAGES_DIR).apply { mkdirs() }
            val mimeType = context.contentResolver.getType(uri) ?: MIME_FALLBACK
            val target = File(dir, "${UUID.randomUUID()}.${mimeType.extension()}")
            // runCatching + rethrow: cleanup runs for ANY failure (dead URI, cap hit, I/O)
            // without a generic catch that detekt flags — the original exception always propagates.
            val sizeBytes =
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> copyCounted(input, output, target) }
                    } ?: throw FileNotFoundException("Cannot open $uri")
                }.getOrElse {
                    target.delete() // never leave a partial file behind
                    throw it
                }
            val probe =
                runCatching { probe(uri) }.getOrElse {
                    // rejected or unreadable image: drop the copied bytes before propagating
                    target.delete()
                    throw it
                }
            // Hash the copied bytes once: the dedupe key for imports and backup integrity.
            val contentHash =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(target.readBytes())
                    .joinToString("") { "%02x".format(it) }
            StoredImage(
                "$IMAGES_DIR/${target.name}",
                mimeType,
                probe.widthPx,
                probe.heightPx,
                sizeBytes,
                probe.isAnimated,
                contentHash,
            )
        }

    suspend fun delete(relPath: String): Unit =
        withContext(Dispatchers.IO) {
            file(relPath).delete()
        }

    /** App-private file for a stored relPath (backup export reads bytes from here). */
    fun file(relPath: String): File = File(context.filesDir, relPath)

    /** Copies [input] to [output] in [COPY_BUFFER_BYTES] chunks, counting bytes; aborts past [maxImportBytes]. */
    private fun copyCounted(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        target: File,
    ): Long {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxImportBytes) {
                // No delete here: copyIn's cleanup (below) owns removing the partial target
                // for ANY failure — deleting here too would be a redundant double-delete.
                throw ImportRejectedException("Import exceeds $maxImportBytes bytes")
            }
            output.write(buffer, 0, read)
        }
        return total
    }

    private data class Probe(
        val widthPx: Int?,
        val heightPx: Int?,
        val isAnimated: Boolean,
    )

    /**
     * Single decode answers dimensions AND animation state (AnimatedImageDrawable = multi-frame).
     * The header listener sees dimensions BEFORE pixels are decoded, so the pixel cap rejects
     * without allocating the bitmap; no setTargetSize, so stored metadata stays truthful.
     */
    private fun probe(uri: Uri): Probe {
        var widthPx: Int? = null
        var heightPx: Int? = null
        val decoded =
            runCatching {
                ImageDecoder.decodeDrawable(
                    ImageDecoder.createSource(context.contentResolver, uri),
                ) { _, info, _ ->
                    val pixels = info.size.width.toLong() * info.size.height.toLong() // Long math: no Int overflow
                    if (pixels > maxDecodePixels) {
                        throw ImportRejectedException("Image decodes to $pixels pixels, cap is $maxDecodePixels")
                    }
                    widthPx = info.size.width
                    heightPx = info.size.height
                }
            }
        // cap rejections propagate; undecodable images stay importable with unknown metadata
        (decoded.exceptionOrNull() as? ImportRejectedException)?.let { throw it }
        val drawable = decoded.getOrNull() ?: return Probe(null, null, false)
        return Probe(widthPx, heightPx, drawable is AnimatedImageDrawable)
    }

    private companion object {
        const val IMAGES_DIR = "images"
        const val MIME_FALLBACK = "application/octet-stream"

        /** 50 MiB — generous for phone photos, bounds storage + decode memory for share-in from any app. */
        const val DEFAULT_MAX_IMPORT_BYTES = 50L * 1024 * 1024

        /** ~200 MP ceiling so real 200 MP phone cameras still import; a decoded ARGB bitmap is ~4 B/px,
         * and the 50 MiB byte cap already bounds compressed input. */
        const val DEFAULT_MAX_DECODE_PIXELS = 200_000_000L

        /** 64 KiB copy chunks — keeps the counting loop's per-read overhead negligible. */
        const val COPY_BUFFER_BYTES = 64 * 1024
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
