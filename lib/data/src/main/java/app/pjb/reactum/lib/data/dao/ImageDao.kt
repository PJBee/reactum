// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags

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
    @Transaction
    fun observeAll(): kotlinx.coroutines.flow.Flow<List<ImageWithTags>>

    @Query(
        """
        SELECT DISTINCT i.* FROM image i
        INNER JOIN image_tag it ON i.id = it.imageId
        WHERE it.tagId IN (:tagIds)
        ORDER BY i.sortOrder ASC
        """,
    )
    @Transaction
    fun imagesForTagsAny(tagIds: Set<Long>): List<ImageWithTags>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM image")
    suspend fun nextSortOrder(): Int

    @Transaction
    suspend fun updateSortOrders(pairs: List<SortOrderUpdate>) {
        pairs.forEach { updateSortOrder(it.id, it.sortOrder) }
    }

    @Query("UPDATE image SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Transaction
    suspend fun insertWithSortOrder(image: Image): Long {
        val sortOrder = nextSortOrder()
        val updatedImage = image.copy(sortOrder = sortOrder)
        return insert(updatedImage)
    }

    @Query("SELECT * FROM image WHERE id = :imageId")
    @Transaction
    suspend fun observeSingleWithTags(imageId: Long): ImageWithTags?

    @Query("DELETE FROM image_tag WHERE imageId IN (:imageIds)")
    suspend fun bulkDeleteRefs(imageIds: List<Long>)

    @Delete
    suspend fun bulkDelete(images: List<Image>)
}
