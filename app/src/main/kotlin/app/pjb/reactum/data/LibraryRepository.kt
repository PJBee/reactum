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
import app.pjb.reactum.data.db.SmartTagPredicate
import app.pjb.reactum.data.db.TagDao
import app.pjb.reactum.data.db.TagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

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

    suspend fun import(
        uris: List<Uri>,
        nameFor: (Uri) -> String? = { null },
    ): List<Long> {
        var position = imageDao.maxPosition() ?: 0
        return uris.map { uri ->
            val stored = storage.copyIn(uri)
            val name = nameFor(uri) ?: displayName(uri) ?: context.getString(R.string.default_image_name)
            position += 1
            val now = System.currentTimeMillis()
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
                ),
            )
        }
    }

    suspend fun rename(
        id: Long,
        name: String,
    ) {
        imageDao.getById(id)?.let {
            imageDao.update(it.copy(name = name, updatedAt = System.currentTimeMillis()))
        }
    }

    /** Replaces the image's tag set; missing tags are created on the fly. Smart-tag names are reserved: ignored. */
    suspend fun setTags(
        id: Long,
        tags: List<String>,
    ) {
        imageDao.clearJunctions(id)
        tags.distinct().forEach { name ->
            if (smartTagDao.getByName(name) != null) return@forEach // reserved: criteria-driven, never manual
            val tagId =
                tagDao.insert(TagEntity(name = name)).takeIf { it != INSERT_IGNORED }
                    ?: tagDao.getByName(name)?.id
                    ?: return@forEach
            imageDao.insertJunction(ImageTagCrossRef(imageId = id, tagId = tagId))
        }
    }

    suspend fun delete(ids: List<Long>) {
        ids.mapNotNull { imageDao.getById(it) }.forEach { storage.delete(it.relPath) }
        imageDao.deleteByIds(ids)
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
     * Unified tag listing for the UI: smart tags first (alphabetical), then manual tags
     * (alphabetical) — order via [TagOrdering], the same rule the IME chip row applies to
     * provider rows (2026-12-27 fix: the two sides had diverged). By default, smart tags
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

    /** Renames a manual tag; renaming onto a reserved smart-tag name is ignored. */
    suspend fun renameTag(
        id: Long,
        name: String,
    ) {
        if (smartTagDao.getByName(name) == null) tagDao.rename(id, name)
    }

    suspend fun deleteTag(id: Long) = tagDao.delete(id)

    /** Deletes the named tags (junctions included); no-op on an empty name list. */
    suspend fun deleteTagsByName(names: List<String>) = tagDao.deleteByName(names)

    suspend fun getById(id: Long): ImageEntity? = imageDao.getById(id)

    suspend fun tagsForImage(id: Long): Flow<List<String>> = tagDao.tagsForImage(id)

    private fun displayName(uri: Uri): String? =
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
