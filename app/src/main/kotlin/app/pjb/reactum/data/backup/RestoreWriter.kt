package app.pjb.reactum.data.backup

import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.ImageEntity
import java.io.File

/**
 * DB-write half of a backup restore (split from [LibraryBackupImporter] for detekt function
 * budgets): row insertion, tag merge/insert, smart-tag apply, and junction wiring, all inside
 * the caller's transaction.
 */
internal class RestoreWriter(
    private val repository: LibraryRepository,
) {
    /** REPLACE: insert rows with saved positions/timestamps, keyed by the copied file. */
    internal fun copiedWithIds(
        copied: List<File>,
        manifest: BackupManifest,
    ): List<Triple<BackupImageEntry, File, Int>> =
        manifest.images.sortedBy { it.position }.mapIndexed { index, entry ->
            Triple(entry, copied[index], entry.position)
        }

    /** MERGE: insert rows at the next contiguous positions after the existing library. */
    internal suspend fun committedWithFreshPositions(
        committed: List<Pair<BackupImageEntry, File>>,
    ): List<Triple<BackupImageEntry, File, Int>> {
        var next = repository.maxPosition()
        return committed.map { (entry, file) ->
            next++
            Triple(entry, file, next)
        }
    }

    /** Insert image rows (saved metadata/timestamps/hash); returns entry file -> new id. */
    internal suspend fun insertImages(rows: List<Triple<BackupImageEntry, File, Int>>): Map<String, Long> {
        val idByFile = mutableMapOf<String, Long>()
        rows.forEach { (entry, file, position) ->
            val id =
                repository.insertImage(
                    ImageEntity(
                        relPath = relPathOf(file),
                        name = entry.name,
                        mimeType = entry.mimeType,
                        widthPx = entry.widthPx,
                        heightPx = entry.heightPx,
                        sizeBytes = entry.sizeBytes,
                        position = position,
                        createdAt = entry.createdAt,
                        updatedAt = entry.updatedAt,
                        isAnimated = entry.isAnimated,
                        contentHash = entry.contentHash,
                    ),
                )
            idByFile[entry.file] = id
        }
        return idByFile
    }

    /** REPLACE tags: wipe happened, so insert every saved tag with its saved sortOrder. */
    internal suspend fun insertTags(manifest: BackupManifest): Map<String, Long> {
        val tagIdByName = mutableMapOf<String, Long>()
        manifest.tags.forEach { tag ->
            tagIdByName[tag.name] = repository.insertTag(tag.name, tag.sortOrder)
        }
        return tagIdByName
    }

    /** MERGE tags: case-insensitive match reuses existing rows; new tags append after existing. */
    internal suspend fun mergeTags(manifest: BackupManifest): Map<String, Long> {
        val tagIdByName = mutableMapOf<String, Long>()
        val existing = repository.allTags()
        existing.forEach { tagIdByName[it.name.lowercase()] = it.id }
        val existingMax = existing.maxOfOrNull { it.sortOrder } ?: 0
        var savedIndex = 0
        manifest.tags.forEach { tag ->
            val key = tag.name.lowercase()
            if (key in tagIdByName) return@forEach // existing copy wins: name/order untouched
            savedIndex++
            tagIdByName[key] = repository.insertTag(tag.name, existingMax + savedIndex)
        }
        return tagIdByName
    }

    /** Smart tags: IGNORE-insert (idempotent), then apply saved keyboard-visibility state. */
    internal suspend fun applySmartTags(manifest: BackupManifest) {
        manifest.smartTags.forEach { tag ->
            repository.insertSmartTag(tag.name, tag.predicate, tag.params)
            repository.setSmartTagHiddenOnKeyboard(tag.name, tag.hiddenOnKeyboard)
        }
        // Built-in GIF smart tag recreated if absent (fresh library or wiped replace).
        repository.insertSmartTag(BUILTIN_GIF_NAME, ANIMATED_PREDICATE, EMPTY_PARAMS)
    }

    /** Junctions from manifest image-file/tag names to the freshly inserted ids. */
    internal suspend fun insertJunctions(
        manifest: BackupManifest,
        idByFile: Map<String, Long>,
        tagIdByName: Map<String, Long>,
    ) {
        manifest.imageTags.forEach { link ->
            val imageId = idByFile[link.image] ?: return@forEach
            val tagId = tagIdByName[link.tag] ?: tagIdByName[link.tag.lowercase()] ?: return@forEach
            repository.insertJunction(imageId, tagId)
        }
    }

    /** Stored files always live under images/; the relPath is the row key. */
    private fun relPathOf(file: File): String = "images/${file.name}"

    private companion object {
        const val BUILTIN_GIF_NAME = "GIF"
        const val ANIMATED_PREDICATE = "ANIMATED"
        const val EMPTY_PARAMS = "{}"
    }
}
