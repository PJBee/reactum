package app.pjb.reactum.data.backup

import android.content.Context
import android.net.Uri
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Restore mode: exact replacement vs. append-merge (agreed design #3). */
enum class RestoreMode {
    REPLACE,
    MERGE,
}

/** Per-image restore failure: display name + short reason, counted instead of thrown. */
data class RestoreFailure(
    val name: String,
    val reason: String,
)

/** Restore outcome for the summary dialog: mode, counts, failed entries. */
data class RestoreSummary(
    val mode: RestoreMode,
    val imported: Int,
    val duplicatesSkipped: Int,
    val failures: List<RestoreFailure>,
)

/**
 * Two-phase backup restore. [validate] stages and fully verifies the archive with NO library
 * write (any failure leaves the current library untouched). [restore] then applies REPLACE or
 * MERGE in one transaction; a DB failure rolls back and deletes the files already copied, so
 * neither mode can leave a half-applied restore.
 *
 * Restored files always land under a fresh `images/<uuid>.<ext>` relPath: exactness lives in
 * the manifest metadata (name, positions, timestamps, tags), never in file names, so a restore
 * can never overwrite an existing stored file.
 */
class LibraryBackupImporter(
    private val context: Context,
    private val repository: LibraryRepository,
    private val settingsRepository: SettingsRepository,
    private val archive: BackupArchive,
) {
    private val writer = RestoreWriter(repository)

    private val stagingDir: File
        get() = File(context.cacheDir, STAGING_DIR)

    /** Phase 1: extract + validate into staging. Throws [BackupRejectedException] on any rule failure. */
    suspend fun validate(
        uri: Uri,
        onProgress: (Float) -> Unit = {},
    ): StagedBackup =
        withContext(Dispatchers.IO) {
            stagingDir.deleteRecursively()
            context.contentResolver.openInputStream(uri)?.use { input ->
                archive.validateAndStage(input, stagingDir)
            } ?: error("cannot open backup for reading")
        }

    /** Drop staging (cancel path); cache is system-cleanable anyway. */
    suspend fun discardStaging() =
        withContext(Dispatchers.IO) {
            stagingDir.deleteRecursively()
        }

    /** Phase 2: apply a validated backup. REPLACE copies-then-swaps; MERGE appends after existing. */
    suspend fun restore(
        staged: StagedBackup,
        mode: RestoreMode,
    ): RestoreSummary =
        when (mode) {
            RestoreMode.REPLACE -> restoreReplace(staged)
            RestoreMode.MERGE -> restoreMerge(staged)
        }

    /** Exact restore: copy staged files, then one transaction wipes and re-inserts everything. */
    @Suppress("TooGenericExceptionCaught") // cleanup boundaries below rethrow after purging copies/orphans
    private suspend fun restoreReplace(staged: StagedBackup): RestoreSummary {
        val manifest = staged.manifest
        val copied = mutableListOf<File>()
        try {
            manifest.images.forEach { entry ->
                copied += copyStaged(entry, staged)
            }
        } catch (e: Exception) {
            // Nothing destructive has happened yet: purge copies and leave the library untouched.
            copied.forEach { it.delete() }
            throw e
        }
        try {
            repository.transaction {
                repository.delete(repository.allImageIds())
                repository.deleteAllTags()
                writer.applySmartTags(manifest)
                val idByFile = writer.insertImages(writer.copiedWithIds(copied, manifest))
                val tagIdByName = writer.insertTags(manifest)
                writer.insertJunctions(manifest, idByFile, tagIdByName)
            }
        } catch (e: Exception) {
            // Transaction rolled back: the copied files are orphans; delete them.
            copied.forEach { it.delete() }
            throw e
        }
        settingsRepository.applyBackupSettings(manifest.settings)
        return RestoreSummary(RestoreMode.REPLACE, manifest.images.size, 0, emptyList())
    }

    /** Append restore: dedupe by hash (existing copy wins), insert committed entries contiguously. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // per-entry copy tolerance + cleanup boundary
    private suspend fun restoreMerge(staged: StagedBackup): RestoreSummary {
        val manifest = staged.manifest
        val existingHashes = repository.allContentHashes().toHashSet()
        val batchHashes = mutableSetOf<String>()
        val failures = mutableListOf<RestoreFailure>()
        var duplicates = 0
        val committed = mutableListOf<Pair<BackupImageEntry, File>>()
        manifest.images.sortedBy { it.position }.forEach { entry ->
            val dest =
                try {
                    copyStaged(entry, staged)
                } catch (e: Exception) {
                    failures += RestoreFailure(entry.name, "copy failed")
                    return@forEach
                }
            val hash = entry.contentHash
            if (hash != null && (hash in existingHashes || !batchHashes.add(hash))) {
                dest.delete()
                duplicates++
                return@forEach
            }
            committed += entry to dest
        }
        try {
            repository.transaction {
                writer.applySmartTags(manifest)
                val idByFile = writer.insertImages(writer.committedWithFreshPositions(committed))
                val tagIdByName = writer.mergeTags(manifest)
                writer.insertJunctions(manifest, idByFile, tagIdByName)
            }
        } catch (e: Exception) {
            committed.forEach { (_, file) -> file.delete() }
            throw e
        }
        return RestoreSummary(RestoreMode.MERGE, committed.size, duplicates, failures)
    }

    /** One staged entry -> stored file under a fresh uuid relPath (never overwrites an existing file). */
    private fun copyStaged(
        entry: BackupImageEntry,
        staged: StagedBackup,
    ): File {
        val source = staged.imageFile(entry)
        val extension = entry.file.substringAfterLast('.', "bin")
        val dest = File(context.filesDir, "images/${UUID.randomUUID()}.$extension")
        dest.parentFile?.mkdirs()
        source.inputStream().use { input -> dest.outputStream().use { input.copyTo(it) } }
        return dest
    }

    private companion object {
        const val STAGING_DIR = "reactum-restore"
    }
}
