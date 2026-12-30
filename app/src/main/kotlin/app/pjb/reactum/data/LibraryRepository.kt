package app.pjb.reactum.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import app.pjb.reactum.R
import app.pjb.reactum.core.TagOrdering
import app.pjb.reactum.data.db.ImageDao
import app.pjb.reactum.data.db.ImageEntity
import app.pjb.reactum.data.db.ImageEntityWithTags
import app.pjb.reactum.data.db.ImageTagCrossRef
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.SmartTagDao
import app.pjb.reactum.data.db.SmartTagEntity
import app.pjb.reactum.data.db.SmartTagPredicate
import app.pjb.reactum.data.db.TagDao
import app.pjb.reactum.data.db.TagEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** Outcome of the ONE tag-creation entry point (settled tag-manager spec §"all creation
 * paths"): trim → non-empty → case-insensitive duplicate → reserved smart name. */
sealed interface TagCreateResult {
    /** Created (or, for an existing manual tag, that tag) — the caller owns the junction. */
    data class Created(
        val tag: TagEntity,
    ) : TagCreateResult

    /** Blank or whitespace-only after trim: never persisted, surface inline. */
    data object Blank : TagCreateResult

    /** Case-insensitive twin already exists; carries the EXISTING name for the message. */
    data class Duplicate(
        val existingName: String,
    ) : TagCreateResult

    /** Smart (criteria-driven) names are reserved; membership is not per-tag editable. */
    data object Reserved : TagCreateResult
}

/** Per-entry import failure: display name + short reason, counted instead of thrown.
 * [kind] classifies the failure so the UI can show an actionable storage message (F-34). */
data class ImportFailure(
    val name: String,
    val reason: String,
    val kind: ImportFailureKind = ImportFailureKind.Other,
)

/** Full-library read snapshot for backup export (single read transaction). */
data class LibrarySnapshot(
    val images: List<ImageEntity>,
    val tags: List<TagEntity>,
    val junctions: List<ImageTagCrossRef>,
    val smartTags: List<SmartTagEntity>,
)

/** Per-entry import result: imported ids in batch order, duplicate skips, counted failures. */
data class ImportOutcome(
    val importedIds: List<Long>,
    val duplicatesSkipped: Int,
    val failures: List<ImportFailure>,
)

/** Single owner of library data: DB rows + copied files move together. */
@Suppress("TooManyFunctions") // cohesive data-layer facade: every library operation lives here by design
class LibraryRepository(
    private val context: Context,
    private val storage: ImageStorage,
    private val imageDao: ImageDao,
    private val tagDao: TagDao,
    private val smartTagDao: SmartTagDao,
    private val database: LibraryDatabase,
) {
    /**
     * Runs [block] in a single write transaction. SQLite serializes writers, so a concurrent
     * write (e.g. a cleanup delete racing an in-flight multi-step write) waits for this
     * transaction to commit or roll back — a cancelled multi-step write never leaves partial
     * rows behind.
     */
    suspend fun <T> transaction(block: suspend () -> T): T = database.withTransaction { block() }

    /**
     * Full-library read snapshot for backup export (single read transaction): images in
     * display order, tags in manual order, junctions, and smart-tag state.
     */
    suspend fun exportSnapshot(): LibrarySnapshot =
        transaction {
            LibrarySnapshot(
                images = imageDao.getAllOrdered(),
                tags = tagDao.getAll(),
                junctions = imageDao.allJunctions(),
                smartTags = smartTagDao.getAll(),
            )
        }

    /**
     * Imports [uris] entry by entry (plan Task 2): a row is inserted per URI whose bytes are
     * not already in the library (SHA-256 [ImageEntity.contentHash]); identical content is
     * skipped and the EXISTING copy wins — its row (name, tags, order, timestamps) and files
     * are untouched, and the duplicate file just copied is deleted. Failures are counted per
     * entry instead of rolling back the batch, so one bad URI no longer discards good ones.
     * Rows are appended after the current max position; position numbering restarts from the
     * committed max on the next call, so skips/failures leave no gap.
     */
    @Suppress("TooGenericExceptionCaught") // UI/data boundary: per-entry failures are counted, never thrown
    suspend fun import(
        uris: List<Uri>,
        nameFor: (Uri) -> String? = { null },
    ): ImportOutcome {
        val imported = mutableListOf<Long>()
        val failures = mutableListOf<ImportFailure>()
        var duplicates = 0
        uris.forEach { uri ->
            var copiedRelPath: String? = null
            try {
                val stored = storage.copyIn(uri)
                copiedRelPath = stored.relPath
                val name = nameFor(uri) ?: displayName(uri) ?: context.getString(R.string.default_image_name)
                var skipped = false
                transaction {
                    if (imageDao.findFirstByContentHash(stored.contentHash) != null) {
                        // Existing copy wins (first by position); the just-copied duplicate is dropped below.
                        skipped = true
                    } else {
                        val position = (imageDao.maxPosition() ?: 0) + 1
                        val now = System.currentTimeMillis()
                        imported +=
                            imageDao.insert(
                                ImageEntity(
                                    name = name,
                                    relPath = stored.relPath,
                                    mimeType = stored.mimeType,
                                    widthPx = stored.widthPx,
                                    heightPx = stored.heightPx,
                                    sizeBytes = stored.sizeBytes,
                                    position = position,
                                    createdAt = now,
                                    updatedAt = now,
                                    isAnimated = stored.isAnimated,
                                    contentHash = stored.contentHash,
                                ),
                            )
                    }
                }
                if (skipped) {
                    storage.delete(stored.relPath)
                    duplicates++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                copiedRelPath?.let { storage.delete(it) } // no bytes leak from a failed entry
                failures +=
                    ImportFailure(
                        resolveName(uri, nameFor),
                        e.message ?: e::class.simpleName.orEmpty(),
                        classifyImportFailure(e),
                    )
            }
        }
        return ImportOutcome(imported, duplicates, failures)
    }

    private fun resolveName(
        uri: Uri,
        nameFor: (Uri) -> String?,
    ): String =
        runCatching { nameFor(uri) ?: displayName(uri) }.getOrNull()
            ?: context.getString(R.string.default_image_name)

    suspend fun rename(
        id: Long,
        name: String,
    ) {
        imageDao.getById(id)?.let {
            imageDao.update(it.copy(name = name, updatedAt = System.currentTimeMillis()))
        }
    }

    /**
     * The ONE tag-creation entry point (settled tag-manager spec): every path — tag-manager
     * FAB, editor sheet, import — routes here so validation cannot diverge. Trim → non-empty
     * → case-insensitive duplicate (manual AND reserved smart names) → append at max+1.
     */
    @Suppress("ReturnCount") // guard-clause validation is the idiomatic shape for a single entry point
    suspend fun createTag(rawName: String): TagCreateResult {
        val name = rawName.trim()
        if (name.isEmpty()) return TagCreateResult.Blank
        if (smartTagDao.findByNameIgnoreCase(name) != null) return TagCreateResult.Reserved
        tagDao.findByNameIgnoreCase(name)?.let { return TagCreateResult.Duplicate(it.name) }
        // Rank computed ONCE: the returned entity reports exactly what was persisted
        // (re-reading maxSortOrder() after the insert could race a concurrent append).
        val order = tagDao.maxSortOrder() + 1
        val id = tagDao.insert(TagEntity(name = name, sortOrder = order))
        return if (id == INSERT_IGNORED) {
            // Lost an insert race (unique index): treat as duplicate of what won.
            TagCreateResult.Duplicate(tagDao.findByNameIgnoreCase(name)?.name ?: name)
        } else {
            TagCreateResult.Created(TagEntity(id = id, name = name, sortOrder = order))
        }
    }

    /**
     * Rename with the SAME invariants as [createTag] — trim → non-empty → reserved smart
     * name → no case-insensitive twin on ANOTHER manual tag (the unique index on
     * `tags.name` would otherwise throw, and an empty name would persist). `sortOrder` is
     * kept: renaming never reorders.
     */
    @Suppress("ReturnCount") // guard-clause validation mirrors createTag
    suspend fun renameTag(
        id: Long,
        rawName: String,
    ): TagCreateResult {
        val name = rawName.trim()
        if (name.isEmpty()) return TagCreateResult.Blank
        val existing = tagDao.getById(id) ?: return TagCreateResult.Blank
        if (name == existing.name) return TagCreateResult.Created(existing) // no-op, still valid
        if (smartTagDao.findByNameIgnoreCase(name) != null) return TagCreateResult.Reserved
        tagDao
            .findByNameIgnoreCase(name)
            ?.takeIf { it.id != id }
            ?.let { return TagCreateResult.Duplicate(it.name) }
        tagDao.rename(id, name)
        return TagCreateResult.Created(existing.copy(name = name))
    }

    /** Replaces the image's tag set; missing tags are created via [createTag].
     * Smart-tag names are reserved: ignored. */
    suspend fun setTags(
        id: Long,
        tags: List<String>,
    ) {
        imageDao.clearJunctions(id)
        tags.distinct().forEach { name ->
            val tagId =
                when (val result = createTag(name)) {
                    is TagCreateResult.Created -> result.tag.id
                    is TagCreateResult.Duplicate -> tagDao.findByNameIgnoreCase(name)?.id
                    TagCreateResult.Blank,
                    TagCreateResult.Reserved,
                    -> null
                } ?: return@forEach
            imageDao.insertJunction(ImageTagCrossRef(imageId = id, tagId = tagId))
        }
    }

    /**
     * Per-smart-tag keyboard-visibility toggle (settled spec 2026-12-27). Hiding removes the
     * tag from the IME chip row + preview drawer only — the library filter bar and Tag
     * manager keep listing it, and matching images stay under "All".
     */
    suspend fun setSmartTagHiddenOnKeyboard(
        name: String,
        hidden: Boolean,
    ) = smartTagDao.setHiddenOnKeyboard(name, hidden)

    /** Manual order is the user's: renumber sortOrder 1..n in the given order (drag settle). */
    suspend fun reorderTags(orderedIds: List<Long>) {
        transaction {
            orderedIds.forEachIndexed { index, tagId -> tagDao.setSortOrder(tagId, index + 1) }
        }
    }

    /** tagId → image count for the manager rows' "name + count". */
    fun observeTagUsageCounts(): Flow<Map<Long, Int>> =
        tagDao.observeUsageCounts().map { rows -> rows.associate { it.tagId to it.count } }

    suspend fun delete(ids: List<Long>) {
        ids.mapNotNull { imageDao.getById(it) }.forEach { storage.delete(it.relPath) }
        imageDao.deleteByIds(ids)
    }

    // --- Backup restore primitives (LibraryBackupImporter); each maps 1:1 to a DAO call. ---

    suspend fun allImageIds(): List<Long> = imageDao.getAllOrdered().map { it.id }

    suspend fun allContentHashes(): List<String> = imageDao.allContentHashes()

    suspend fun allTags(): List<TagEntity> = tagDao.getAll()

    suspend fun deleteAllTags() = tagDao.deleteAll()

    suspend fun insertImage(entity: ImageEntity): Long = imageDao.insert(entity)

    suspend fun insertTag(
        name: String,
        sortOrder: Int,
    ): Long = tagDao.insert(TagEntity(name = name, sortOrder = sortOrder))

    suspend fun insertSmartTag(
        name: String,
        predicate: String,
        params: String,
    ) {
        smartTagDao.insert(SmartTagEntity(name = name, predicate = predicate, params = params))
    }

    /** Highest used position (merge-restore appends contiguously after it). */
    suspend fun maxPosition(): Int = imageDao.maxPosition() ?: 0

    suspend fun insertJunction(
        imageId: Long,
        tagId: Long,
    ) {
        imageDao.insertJunction(ImageTagCrossRef(imageId = imageId, tagId = tagId))
    }

    /** Gap-free renumbering: first id in the list gets position 1. */
    suspend fun reorder(orderedIds: List<Long>) {
        imageDao.updatePositions(orderedIds.mapIndexed { index, id -> id to index + 1 })
    }

    fun observeLibrary(): Flow<List<ImageEntityWithTags>> = imageDao.observeAll()

    fun search(q: String): Flow<List<ImageEntityWithTags>> = imageDao.search(q)

    /** Smart-tag names filter by criteria (GIF → animated images); manual tags filter by junction rows. */
    fun byTag(tag: String): Flow<List<ImageEntityWithTags>> =
        flow {
            val predicate = smartTagDao.getByName(tag)?.let { SmartTagPredicate.fromName(it.predicate) }
            emitAll(
                when (predicate) {
                    SmartTagPredicate.ANIMATED -> imageDao.byAnimated()
                    null -> imageDao.byTag(tag)
                },
            )
        }

    fun observeTags(): Flow<List<TagEntity>> = tagDao.observeAll()

    /**
     * Unified tag listing for the UI: smart tags first (alphabetical), then manual tags in
     * the PERSISTED manual order (`tags.sortOrder` — drag in the tag manager; settled
     * tag-manager spec 2026-12-27) — order via [TagOrdering], the same rule the IME chip
     * row applies to provider rows (2026-12-27 fix: the two sides had diverged). By default, smart tags
     * with ZERO matching images are omitted — the chip/filter row must not advertise a
     * criteria that currently matches nothing (e.g. GIF on an empty library). Pass
     * [includeEmptySmartTags] = true for the management view, which lists criteria even when
     * empty (TagManager decision: chips filter, management informs). Manual tags are never
     * filtered.
     */
    fun observeAllTagsUnified(includeEmptySmartTags: Boolean = false): Flow<List<UnifiedTag>> =
        combine(
            smartTagDao.observeAll(),
            smartTagDao.observeMatchCounts(),
            tagDao.observeAll(),
        ) { smart, matchCounts, manual ->
            val countByName = matchCounts.associateBy { it.name }
            val visibleSmart =
                if (includeEmptySmartTags) {
                    smart
                } else {
                    smart.filter { (countByName[it.name]?.matchCount ?: 0) > 0 }
                }
            val byName =
                (visibleSmart.map { UnifiedTag.Smart(it) } + manual.map { UnifiedTag.Manual(it) })
                    .associateBy { it.name }
            TagOrdering
                .unified(
                    smart = visibleSmart.map { it.name },
                    manual = manual.map { it.name },
                ).map { byName.getValue(it) }
        }

    /**
     * Unified tag names for KEYBOARD surfaces only (the preview drawer, both hosts): smart
     * tags hidden from the keyboard drop out; everything else matches [observeAllTagsUnified]
     * (order included). The library filter bar deliberately does NOT use this — it keeps
     * showing hidden smart tags (settled spec 2026-12-27, keyboard-only scope).
     */
    fun observeKeyboardVisibleTagNames(): Flow<List<String>> =
        observeAllTagsUnified()
            .map { tags: List<UnifiedTag> ->
                tags
                    .filterNot { it is UnifiedTag.Smart && it.entity.hiddenOnKeyboard }
                    .map { it.name }
            }

    suspend fun deleteTag(id: Long) = tagDao.delete(id)

    /** Deletes the named tags (junctions included); no-op on an empty name list. */
    suspend fun deleteTagsByName(names: List<String>) = tagDao.deleteByName(names)

    suspend fun getById(id: Long): ImageEntity? = imageDao.getById(id)

    suspend fun tagsForImage(id: Long): Flow<List<String>> = tagDao.tagsForImage(id)

    /** Provider display name for a content URI (backup destination label); null when unqueryable. */
    fun displayName(uri: Uri): String? =
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            }

    private companion object {
        const val INSERT_IGNORED = -1L
    }
}
