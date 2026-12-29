package app.pjb.reactum.data.backup

import app.pjb.reactum.data.backup.BackupRejection.CAP_EXCEEDED
import app.pjb.reactum.data.backup.BackupRejection.HASH_MISMATCH
import app.pjb.reactum.data.backup.BackupRejection.INVALID
import app.pjb.reactum.data.backup.BackupRejection.MISSING_FILE
import app.pjb.reactum.data.backup.BackupRejection.NEWER_FORMAT
import app.pjb.reactum.data.backup.BackupRejection.SIZE_MISMATCH
import app.pjb.reactum.data.backup.BackupRejection.UNKNOWN_PREDICATE
import app.pjb.reactum.data.backup.BackupRejection.ZIP_SLIP
import app.pjb.reactum.data.db.SmartTagPredicate
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Why a backup was refused; the UI maps each to user-facing copy. */
enum class BackupRejection {
    NEWER_FORMAT,
    INVALID,
    MISSING_FILE,
    SIZE_MISMATCH,
    HASH_MISMATCH,
    ZIP_SLIP,
    CAP_EXCEEDED,
    UNKNOWN_PREDICATE,
}

/** Thrown by [BackupArchive.validateAndStage] before any library write; carries the reason. */
class BackupRejectedException(
    val rejection: BackupRejection,
    message: String,
) : Exception(message)

/** A fully validated backup: parsed manifest + staged image files under [stagingDir]. */
data class StagedBackup(
    val manifest: BackupManifest,
    val stagingDir: File,
) {
    /** Staged bytes for a manifest entry; callers resolve paths only via the manifest `file` field. */
    fun imageFile(entry: BackupImageEntry): File = File(stagingDir, entry.file)
}

/**
 * Versioned ZIP backup format (formatVersion 1): `manifest.json` + `images/<basename>` entries,
 * written with java.util.zip (no new dependency; images are already compressed). The version
 * field keeps the door open for a container change later.
 *
 * [write] streams images first and the manifest last, so a truncated archive never presents a
 * complete manifest. [validateAndStage] enforces every validation rule BEFORE any library
 * write: strict JSON, format/schema gates, zip-slip-proof entry names, per-entry size +
 * SHA-256 verification, entry/byte caps, known smart-tag predicates, and no unreferenced entries.
 */
class BackupArchive(
    private val maxBackupImages: Int = MAX_BACKUP_IMAGES,
    private val maxBackupEntries: Int = MAX_BACKUP_ENTRIES,
    private val maxEntryBytes: Long = MAX_BACKUP_ENTRY_BYTES,
    private val maxTotalBytes: Long = MAX_BACKUP_TOTAL_UNCOMPRESSED_BYTES,
) {
    fun write(
        manifest: BackupManifest,
        imageFiles: Map<String, File>,
        out: OutputStream,
    ) {
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            // Images first: a truncated archive never presents a complete manifest.
            manifest.images.forEach { entry ->
                val file = imageFiles[entry.file] ?: error("no file for ${entry.file}")
                zip.putNextEntry(ZipEntry(entry.file))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(MANIFEST_NAME))
            zip.write(manifest.toJson().toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    fun validateAndStage(
        zip: InputStream,
        stagingDir: File,
    ): StagedBackup {
        stagingDir.deleteRecursively()
        stagingDir.mkdirs()
        val read = readEntries(zip, stagingDir)
        return StagedBackup(verifyManifest(read.manifestBytes, read.staged), stagingDir)
    }

    /** Streams the archive once: manifest captured, image entries size/hash-verified and staged. */
    private fun readEntries(
        zip: InputStream,
        stagingDir: File,
    ): EntriesRead {
        val state = ReadState()
        try {
            ZipInputStream(zip.buffered()).use { zipIn -> readLoop(zipIn, stagingDir, state) }
        } catch (e: ZipException) {
            // Android's ZipInputStream blocks traversal paths at the platform level before
            // requireSafeEntryName sees them; any other ZipException is a corrupt archive.
            val rejection = if (e.message?.contains("Invalid zip entry path") == true) ZIP_SLIP else INVALID
            reject(rejection, "unreadable zip entry: ${e.message}")
        }
        return EntriesRead(state.manifestBytes, state.staged)
    }

    private fun readLoop(
        zipIn: ZipInputStream,
        stagingDir: File,
        state: ReadState,
    ) {
        while (true) {
            val entry = zipIn.nextEntry ?: break
            state.entries++
            if (state.entries > maxBackupEntries) reject(CAP_EXCEEDED, "more than $maxBackupEntries entries")
            val name = entry.name
            when {
                name.endsWith("/") -> Unit // directory entry: harmless, carries no data
                name == MANIFEST_NAME -> state.manifestBytes = zipIn.readBytes()
                else -> {
                    state.totalBytes += stageEntry(zipIn, name, stagingDir, state.buffer, state.staged)
                    if (state.totalBytes > maxTotalBytes) reject(CAP_EXCEEDED, "archive over $maxTotalBytes bytes")
                }
            }
        }
    }

    /** Verifies one image entry against the caps and stages it under [stagingDir]; returns its size. */
    private fun stageEntry(
        zipIn: ZipInputStream,
        name: String,
        stagingDir: File,
        buffer: ByteArray,
        staged: MutableMap<String, StagedImage>,
    ): Long {
        requireSafeEntryName(name)
        if (staged.containsKey(name)) reject(INVALID, "duplicate entry $name")
        val target = File(stagingDir, name) // name verified safe: no "/", "..", leading separator
        target.parentFile?.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        target.outputStream().use { out ->
            while (true) {
                val read = zipIn.read(buffer)
                if (read < 0) break
                size += read
                if (size > maxEntryBytes) reject(CAP_EXCEEDED, "$name over $maxEntryBytes bytes")
                out.write(buffer, 0, read)
                digest.update(buffer, 0, read)
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        staged[name] = StagedImage(size, hash)
        return size
    }

    /** Format gates, per-entry integrity, strict referencing, and smart-tag knowledge. */
    private fun verifyManifest(
        manifestBytes: ByteArray?,
        staged: Map<String, StagedImage>,
    ): BackupManifest {
        val manifest = parseManifest(manifestBytes)
        if (manifest.formatVersion > FORMAT_VERSION || manifest.dbSchemaVersion > DB_SCHEMA_VERSION) {
            reject(
                NEWER_FORMAT,
                "backup format ${manifest.formatVersion}/${manifest.dbSchemaVersion} is newer than this Reactum",
            )
        }
        if (manifest.images.size > maxBackupImages) reject(CAP_EXCEEDED, "more than $maxBackupImages images")
        manifest.images.forEach { entry ->
            val info = staged[entry.file] ?: reject(MISSING_FILE, "missing ${entry.file}")
            if (info.size != entry.sizeBytes) reject(SIZE_MISMATCH, "${entry.file} size mismatch")
            val hash = entry.contentHash ?: return@forEach // legacy row: no integrity anchor
            if (info.hash != hash) reject(HASH_MISMATCH, "${entry.file} hash mismatch")
        }
        // Strict: an unreferenced entry means tampering or corruption.
        if (staged.keys != manifest.images.map { it.file }.toSet()) reject(INVALID, "unreferenced entries")
        manifest.smartTags.forEach { tag ->
            if (SmartTagPredicate.fromName(tag.predicate) == null || tag.params != "{}") {
                reject(UNKNOWN_PREDICATE, "unknown smart tag ${tag.name}")
            }
        }
        return manifest
    }

    /** Entry names are lookup keys only, never file-system writes; staging rebuilds from them
     * after this check (no "/", no "..", no leading separator, non-empty remainder). */
    private fun requireSafeEntryName(name: String) {
        if (!name.startsWith("images/")) reject(ZIP_SLIP, "entry outside images/: $name")
        val remainder = name.removePrefix("images/")
        if (remainder.isEmpty() || remainder.startsWith("/") || remainder.contains("/")) {
            reject(ZIP_SLIP, "unsafe entry name: $name")
        }
        if (remainder.contains("..")) reject(ZIP_SLIP, "unsafe entry name: $name")
    }

    private fun parseManifest(bytes: ByteArray?): BackupManifest {
        if (bytes == null) reject(INVALID, "manifest.json missing")
        return try {
            BackupManifest.fromJson(JSONObject(String(bytes, Charsets.UTF_8)))
        } catch (e: JSONException) {
            reject(INVALID, "manifest.json invalid: ${e.message}")
        }
    }

    private fun reject(
        rejection: BackupRejection,
        message: String,
    ): Nothing = throw BackupRejectedException(rejection, message)

    private data class StagedImage(
        val size: Long,
        val hash: String,
    )

    private class EntriesRead(
        val manifestBytes: ByteArray?,
        val staged: Map<String, StagedImage>,
    )

    /** Mutable read-loop state; one instance per [readEntries] call. */
    private inner class ReadState {
        val staged = mutableMapOf<String, StagedImage>()
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var manifestBytes: ByteArray? = null
        var entries = 0
        var totalBytes = 0L
    }

    companion object {
        const val FORMAT_VERSION = 1

        /** Mirrors LibraryDatabase.version; bump both together. */
        const val DB_SCHEMA_VERSION = 5

        internal const val MANIFEST_NAME = "manifest.json"

        /** Generous phone-library bound. */
        const val MAX_BACKUP_IMAGES = 5_000

        /** Total ZIP entries, manifest included. */
        const val MAX_BACKUP_ENTRIES = 10_000

        /** Mirrors ImageStorage.DEFAULT_MAX_IMPORT_BYTES (50 MiB). */
        const val MAX_BACKUP_ENTRY_BYTES = 50L * 1024 * 1024

        /** Decompression-bomb bound (2 GiB). */
        const val MAX_BACKUP_TOTAL_UNCOMPRESSED_BYTES = 2L * 1024 * 1024 * 1024

        /** 64 KiB streaming buffer; per-read overhead stays negligible. */
        private const val COPY_BUFFER_BYTES = 64 * 1024
    }
}
