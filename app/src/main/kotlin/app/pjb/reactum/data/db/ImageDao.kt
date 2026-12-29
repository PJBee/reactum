package app.pjb.reactum.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
@Suppress("TooManyFunctions") // Room DAO: one abstract method per query; splitting fragments schema access
abstract class ImageDao {
    @Insert
    abstract suspend fun insert(image: ImageEntity): Long

    @Update
    abstract suspend fun update(image: ImageEntity)

    @Query("SELECT * FROM images WHERE id = :id")
    abstract suspend fun getById(id: Long): ImageEntity?

    @Query("SELECT MAX(position) FROM images")
    abstract suspend fun maxPosition(): Int?

    @Query(
        "SELECT images.*, (SELECT group_concat(t.name, char(31)) FROM image_tags jt " +
            "JOIN tags t ON t.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t.sortOrder ASC, t.name ASC) AS tagsCsv " +
            "FROM images ORDER BY images.position ASC LIMIT :limit OFFSET :offset",
    )
    abstract suspend fun page(
        limit: Int,
        offset: Int,
    ): List<ImageEntityWithTags>

    /**
     * Provider page query (design decision 8): manual tagsCsv kept intact alongside a
     * smartTagsCsv subselect that evaluates smart-tag predicates in SQL. v1 knows one
     * predicate (ANIMATED ↔ isAnimated); new predicates extend the CASE, not the caller.
     * Smart tags hidden from the keyboard (hiddenOnKeyboard = 1) are excluded, so the
     * IME's COL_SMART_TAGS never contains them while library views still list them.
     */
    @Query(
        "SELECT images.*, " +
            "(SELECT group_concat(t.name, char(31)) FROM image_tags jt " +
            "JOIN tags t ON t.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t.sortOrder ASC, t.name ASC) AS tagsCsv, " +
            "(SELECT group_concat(st.name, char(31)) FROM smart_tags st " +
            "WHERE CASE st.predicate WHEN 'ANIMATED' THEN images.isAnimated = 1 ELSE 0 END " +
            "AND st.hiddenOnKeyboard = 0) AS smartTagsCsv " +
            "FROM images ORDER BY images.position ASC LIMIT :limit OFFSET :offset",
    )
    abstract suspend fun pageWithSmartTags(
        limit: Int,
        offset: Int,
    ): List<ImageEntityWithSmartTags>

    /** Single-row provider query (design decision 8): both tag columns for one image. */
    @Query(
        "SELECT images.*, " +
            "(SELECT group_concat(t.name, char(31)) FROM image_tags jt " +
            "JOIN tags t ON t.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t.sortOrder ASC, t.name ASC) AS tagsCsv, " +
            "(SELECT group_concat(st.name, char(31)) FROM smart_tags st " +
            "WHERE CASE st.predicate WHEN 'ANIMATED' THEN images.isAnimated = 1 ELSE 0 END " +
            "AND st.hiddenOnKeyboard = 0) AS smartTagsCsv " +
            "FROM images WHERE images.id = :id",
    )
    abstract suspend fun getByIdWithSmartTags(id: Long): ImageEntityWithSmartTags?

    @Query("UPDATE images SET position = :position WHERE id = :id")
    abstract suspend fun updatePosition(
        id: Long,
        position: Int,
    )

    @Transaction
    open suspend fun updatePositions(entries: List<Pair<Long, Int>>) {
        entries.forEach { (id, position) -> updatePosition(id, position) }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertJunction(ref: ImageTagCrossRef)

    @Query("DELETE FROM image_tags WHERE imageId = :imageId")
    abstract suspend fun clearJunctions(imageId: Long)

    @Query("DELETE FROM image_tags WHERE imageId IN (:ids)")
    abstract suspend fun deleteJunctionsFor(ids: List<Long>)

    @Query("DELETE FROM images WHERE id IN (:ids)")
    abstract suspend fun deleteImagesByIds(ids: List<Long>)

    @Transaction
    open suspend fun deleteByIds(ids: List<Long>) {
        deleteJunctionsFor(ids)
        deleteImagesByIds(ids)
    }

    @Query(
        "SELECT images.*, (SELECT group_concat(t.name, char(31)) FROM image_tags jt " +
            "JOIN tags t ON t.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t.sortOrder ASC, t.name ASC) AS tagsCsv " +
            "FROM images ORDER BY images.position ASC",
    )
    abstract fun observeAll(): Flow<List<ImageEntityWithTags>>

    @Query(
        "SELECT images.*, (SELECT group_concat(t.name, char(31)) FROM image_tags jt " +
            "JOIN tags t ON t.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t.sortOrder ASC, t.name ASC) AS tagsCsv " +
            "FROM images WHERE images.name LIKE '%' || :q || '%' ORDER BY images.position ASC",
    )
    abstract fun search(q: String): Flow<List<ImageEntityWithTags>>

    @Query(
        "SELECT images.*, (SELECT group_concat(t2.name, char(31)) FROM image_tags jt " +
            "JOIN tags t2 ON t2.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t2.sortOrder ASC, t2.name ASC) AS tagsCsv " +
            "FROM images JOIN image_tags jt ON jt.imageId = images.id " +
            "JOIN tags t ON t.id = jt.tagId WHERE t.name = :tag ORDER BY images.position ASC",
    )
    abstract fun byTag(tag: String): Flow<List<ImageEntityWithTags>>

    @Query(
        "SELECT images.*, (SELECT group_concat(t2.name, char(31)) FROM image_tags jt " +
            "JOIN tags t2 ON t2.id = jt.tagId WHERE jt.imageId = images.id " +
            "ORDER BY t2.sortOrder ASC, t2.name ASC) AS tagsCsv " +
            "FROM images WHERE images.isAnimated = 1 ORDER BY images.position ASC",
    )
    abstract fun byAnimated(): Flow<List<ImageEntityWithTags>>

    /** Legacy rows whose animation state the one-time backfill still has to decode. */
    @Query("SELECT * FROM images WHERE isAnimated = 0")
    abstract suspend fun rowsWithUnknownAnimation(): List<ImageEntity>

    @Query("UPDATE images SET isAnimated = :animated WHERE id = :id")
    abstract suspend fun setAnimated(
        id: Long,
        animated: Boolean,
    )

    /** Legacy rows whose content hash the one-time startup backfill still has to compute. */
    @Query("SELECT * FROM images WHERE contentHash IS NULL")
    abstract suspend fun rowsMissingContentHash(): List<ImageEntity>

    @Query("UPDATE images SET contentHash = :hash WHERE id = :id")
    abstract suspend fun setContentHash(
        id: Long,
        hash: String,
    )

    /** First image with this exact content (position ASC): the "existing copy wins" anchor for import dedupe. */
    @Query("SELECT * FROM images WHERE contentHash = :hash ORDER BY position ASC LIMIT 1")
    abstract suspend fun findFirstByContentHash(hash: String): ImageEntity?

    /** Full library in display order (backup export snapshot). */
    @Query("SELECT * FROM images ORDER BY position ASC")
    abstract suspend fun getAllOrdered(): List<ImageEntity>

    /** Every non-null content hash (merge-restore dedupe: existing copies win). */
    @Query("SELECT contentHash FROM images WHERE contentHash IS NOT NULL")
    abstract suspend fun allContentHashes(): List<String>

    /** Every image-tag junction (backup export snapshot). */
    @Query("SELECT * FROM image_tags")
    abstract suspend fun allJunctions(): List<ImageTagCrossRef>
}
