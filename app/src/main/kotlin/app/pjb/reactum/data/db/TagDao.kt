package app.pjb.reactum.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): TagEntity?

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("UPDATE tags SET name = :name WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
    )

    @Query(
        "SELECT t.name FROM tags t " +
            "JOIN image_tags jt ON jt.tagId = t.id " +
            "WHERE jt.imageId = :imageId ORDER BY t.name ASC",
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
