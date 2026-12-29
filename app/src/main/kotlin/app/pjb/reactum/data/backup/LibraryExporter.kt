package app.pjb.reactum.data.backup

import android.content.Context
import android.net.Uri
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.LibrarySnapshot
import app.pjb.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Per-image export failure: display name + short reason, counted instead of thrown. */
data class ExportFailure(
    val name: String,
    val reason: String,
)

/** Export outcome for the summary dialog: counts, total bytes, destination label, failures. */
data class ExportSummary(
    val exportedImages: Int,
    val totalBytes: Long,
    val destinationName: String,
    val failures: List<ExportFailure>,
)

/** Archive build result: manifest, staged source files, and per-image failures. */
internal data class BuildResult(
    val manifest: BackupManifest,
    val imageFiles: Map<String, File>,
    val failures: List<ExportFailure>,
)

/**
 * Writes a versioned ZIP backup of the whole library to a SAF destination.
 *
 * The archive is built in a cache temp file first; only a complete write is copied to the
 * chosen URI. Cancel or any error deletes the temp file and best-effort deletes the partial
 * destination, so a failed export never leaves a half-written backup at the destination.
 */
class LibraryExporter(
    private val context: Context,
    private val repository: LibraryRepository,
    private val settingsRepository: SettingsRepository,
    private val storage: ImageStorage,
    private val archive: BackupArchive,
) {
    @Suppress("TooGenericExceptionCaught") // cleanup boundary: cancel/failure must purge partials, then rethrow
    suspend fun export(
        destinationUri: Uri,
        onProgress: (Float) -> Unit = {},
    ): ExportSummary =
        withContext(Dispatchers.IO) {
            val snapshot = repository.exportSnapshot()
            val tempDir =
                File(context.cacheDir, EXPORT_DIR)
                    .apply {
                        deleteRecursively()
                        mkdirs()
                    }
            val tempZip = File(tempDir, "reactum-backup.zip")
            try {
                val build = buildManifest(snapshot, settingsRepository.exportSettings(), onProgress)
                tempZip.outputStream().use { out -> archive.write(build.manifest, build.imageFiles, out) }
                context.contentResolver.openOutputStream(destinationUri, "w")?.use { out ->
                    tempZip.inputStream().use { it.copyTo(out) }
                } ?: error("cannot open destination for writing")
                ExportSummary(
                    exportedImages = build.manifest.images.size,
                    totalBytes = build.imageFiles.values.sumOf { it.length() },
                    destinationName = repository.displayName(destinationUri) ?: tempZip.name,
                    failures = build.failures,
                )
            } catch (e: Exception) {
                // Cancel or failure: no partial backup at the destination, no temp litter.
                tempZip.delete()
                runCatching { context.contentResolver.delete(destinationUri, null, null) }
                throw e
            }
        }

    /** Snapshot -> manifest + source file map; unreadable images become counted failures.
     * Internal seam: instrumented tests build + write to a stream and re-validate. */
    internal fun buildManifest(
        snapshot: LibrarySnapshot,
        settings: BackupSettings,
        onProgress: (Float) -> Unit,
    ): BuildResult {
        val tagNameById = snapshot.tags.associate { it.id to it.name }
        val imageFiles = mutableMapOf<String, File>()
        val entryFileById = mutableMapOf<Long, String>()
        val entries = mutableListOf<BackupImageEntry>()
        val failures = mutableListOf<ExportFailure>()
        snapshot.images.forEachIndexed { index, image ->
            val file = storage.file(image.relPath)
            if (!file.isFile) {
                failures += ExportFailure(image.name, "file missing")
                return@forEachIndexed
            }
            val entryName = "images/${file.name}"
            imageFiles[entryName] = file
            entryFileById[image.id] = entryName
            entries +=
                BackupImageEntry(
                    file = entryName,
                    name = image.name,
                    mimeType = image.mimeType,
                    widthPx = image.widthPx,
                    heightPx = image.heightPx,
                    sizeBytes = image.sizeBytes,
                    position = image.position,
                    createdAt = image.createdAt,
                    updatedAt = image.updatedAt,
                    isAnimated = image.isAnimated,
                    contentHash = image.contentHash,
                )
            onProgress((index + 1).toFloat() / snapshot.images.size.coerceAtLeast(1))
        }
        val manifest =
            BackupManifest(
                formatVersion = BackupArchive.FORMAT_VERSION,
                appVersionName = BuildConfig.VERSION_NAME,
                dbSchemaVersion = BackupArchive.DB_SCHEMA_VERSION,
                createdAt = System.currentTimeMillis(),
                images = entries,
                tags = snapshot.tags.map { BackupTagEntry(name = it.name, sortOrder = it.sortOrder) },
                imageTags =
                    snapshot.junctions.mapNotNull { junction ->
                        val file = entryFileById[junction.imageId] ?: return@mapNotNull null
                        val tag = tagNameById[junction.tagId] ?: return@mapNotNull null
                        BackupImageTagEntry(image = file, tag = tag)
                    },
                smartTags =
                    snapshot.smartTags.map {
                        BackupSmartTagEntry(
                            name = it.name,
                            predicate = it.predicate,
                            params = it.params,
                            hiddenOnKeyboard = it.hiddenOnKeyboard,
                        )
                    },
                settings = settings,
            )
        return BuildResult(manifest, imageFiles, failures)
    }

    private companion object {
        const val EXPORT_DIR = "reactum-export"
    }
}
