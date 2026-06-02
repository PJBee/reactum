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
import app.pjb.reactum.lib.data.entity.Tag
import app.pjb.reactum.lib.data.entity.TagWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: Tag): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tags: List<Tag>)

    @Update
    suspend fun update(tag: Tag)

    @Delete
    suspend fun delete(tag: Tag)

    @Query("SELECT * FROM tag ORDER BY name ASC")
    fun observeAll(): Flow<List<Tag>>

    @Query("SELECT * FROM tag ORDER BY name ASC")
    suspend fun getAll(): List<Tag>

    @Query("SELECT * FROM tag WHERE id = :tagId")
    suspend fun getById(tagId: Long): Tag?

    @Query("SELECT t.*, (SELECT COUNT(*) FROM image_tag WHERE tagId = t.id) AS imageCount FROM tag t ORDER BY t.name ASC")
    fun observeAllWithImageCount(): Flow<List<TagWithCount>>

    @Transaction
    suspend fun setTagsForImage(imageId: Long, tagIds: Set<Long>) {
        deleteAllFromImage(imageId)
        if (tagIds.isNotEmpty()) {
            insertRefs(imageId, tagIds)
        }
    }

    @Query("DELETE FROM image_tag WHERE imageId = :imageId")
    suspend fun deleteAllFromImage(imageId: Long)

    @Insert
    suspend fun insertRefs(crossRefs: List<app.pjb.reactum.lib.data.entity.ImageTagCrossRef>)

    private suspend fun insertRefs(imageId: Long, tagIds: Set<Long>) {
        val refs = tagIds.map { tagId ->
            app.pjb.reactum.lib.data.entity.ImageTagCrossRef(imageId, tagId)
        }
        insertRefs(refs)
    }
}
