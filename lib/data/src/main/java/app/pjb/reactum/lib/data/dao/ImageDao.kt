package app.pjb.reactum.lib.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(image: Image): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(images: List<Image>)

    @Update
    suspend fun update(image: Image)

    @Delete
    suspend fun delete(image: Image)

    @Query("SELECT * FROM image WHERE id = :imageId")
    suspend fun queryById(imageId: Long): Image?

    @Query("SELECT * FROM image ORDER BY sortOrder ASC")
    @Relation
    fun observeAll(): Flow<List<ImageWithTags>>

    @Transaction
    @Query(
        """
        SELECT DISTINCT i.* FROM image i
        INNER JOIN image_tag it ON i.id = it.imageId
        WHERE it.tagId IN (:tagIds)
        ORDER BY i.sortOrder ASC
        """,
    )
    @Transaction
    fun imagesForTagsAny(tagIds: Set<Long>): Flow<List<ImageWithTags>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM image")
    suspend fun nextSortOrder(): Int

    data class SortOrderUpdate(val id: Long, val sortOrder: Int)

    @Transaction
    @Query("")
    suspend fun updateSortOrders(pairs: List<SortOrderUpdate>) {
        pairs.forEach { updateSortOrder(it.id, it.sortOrder) }
    }

    @Query("UPDATE image SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)
}
