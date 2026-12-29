package app.pjb.reactum.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Row for [TagDao.observeUsageCounts]. */
data class TagUsageCount(
    val tagId: Long,
    val count: Int,
)

@Dao
@Suppress("TooManyFunctions") // Room DAO: one abstract method per query; splitting fragments schema access
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): TagEntity?

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TagEntity?

    /** Manual order is the user's (settled tag-manager spec): sortOrder ASC, name as the
     * stable tie-break for unranked (0) legacy rows. Chip rows follow this listing. */
    @Query("SELECT * FROM tags ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    /** Highest manual rank; new tags append at max+1 (settled tag-manager spec). */
    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM tags")
    suspend fun maxSortOrder(): Int

    /** All tags in persisted manual order (backup export snapshot). */
    @Query("SELECT * FROM tags ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<TagEntity>

    /** Delete every manual tag (backup REPLACE; junctions cascade via FK). */
    @Query("DELETE FROM tags")
    suspend fun deleteAll()

    /** Case-insensitive lookup for the single creation entry point's duplicate check. */
    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): TagEntity?

    @Query("UPDATE tags SET sortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(
        id: Long,
        order: Int,
    )

    /** Per-tag image counts for the manager rows' "name + count" (settled spec). */
    @Query("SELECT tagId, COUNT(*) AS count FROM image_tags GROUP BY tagId")
    fun observeUsageCounts(): Flow<List<TagUsageCount>>

    @Query("UPDATE tags SET name = :name WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
    )

    /** Tag names for an image in the persisted manual order (settled tag-manager spec):
     * every tag listing follows `tags.sortOrder`, name as the stable tie-break. */
    @Query(
        "SELECT t.name FROM tags t " +
            "JOIN image_tags jt ON jt.tagId = t.id " +
            "WHERE jt.imageId = :imageId ORDER BY t.sortOrder ASC, t.name ASC",
    )
    fun tagsForImage(imageId: Long): Flow<List<String>>

    @Query("DELETE FROM image_tags WHERE tagId = :id")
    suspend fun deleteJunctionsFor(id: Long)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTagById(id: Long)

    @Query("DELETE FROM image_tags WHERE tagId IN (SELECT id FROM tags WHERE name IN (:names))")
    suspend fun deleteJunctionsForNames(names: List<String>)

    @Query("DELETE FROM tags WHERE name IN (:names)")
    suspend fun deleteTagsByName(names: List<String>)

    @Transaction
    suspend fun delete(id: Long) {
        deleteJunctionsFor(id)
        deleteTagById(id)
    }

    /** Deletes the named tags together with their image junctions. */
    @Transaction
    suspend fun deleteByName(names: List<String>) {
        if (names.isEmpty()) return
        deleteJunctionsForNames(names)
        deleteTagsByName(names)
    }
}
