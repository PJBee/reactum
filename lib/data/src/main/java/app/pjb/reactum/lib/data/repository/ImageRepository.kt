// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.repository

import android.content.Context
import android.net.Uri
import app.pjb.reactum.lib.data.dao.ImageDao
import app.pjb.reactum.lib.data.dao.SortOrderUpdate
import app.pjb.reactum.lib.data.dao.TagDao
import app.pjb.reactum.lib.data.db.AppDatabase
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.entity.SmartTag
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.ImageBrowser
import app.pjb.reactum.source.api.SourceImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class ImageRepository(
    context: Context,
    private val db: AppDatabase? = null,
) : ImageBrowser {
    private val database: AppDatabase = db ?: AppDatabase.build(context)
    private val imageDao: ImageDao = database.imageDao()
    private val tagDao: TagDao = database.tagDao()
    private val fileStore = ImageFileStore(context)

    override fun getImages(): Flow<List<SourceImage>> = observeAll().map { list ->
        list.map { iwts ->
            SourceImage(
                sourceId = "local",
                remoteId = iwts.image.fileName,
                previewUri = fileStore.providerUriFor(iwts.image.fileName),
                mimeType = iwts.image.mimeType,
                attribution = iwts.image.displayName,
            )
        }
    }

    fun observeAll(): Flow<List<ImageWithTags>> {
        return imageDao.observeAll()
            .catch { emit(emptyList()) }
            .flowOn(Dispatchers.IO)
    }

    fun observeForTags(tagIds: Set<Long>): Flow<List<ImageWithTags>> {
        return if (tagIds.isEmpty()) {
            observeAll()
        } else {
            flow { emit(imageDao.imagesForTagsAny(tagIds)) }
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)
        }
    }

    suspend fun import(
        source: Uri,
        displayName: String? = null,
        tagIds: Set<Long> = emptySet(),
    ) {
        val stored = fileStore.import(source)
        val resolvedDisplayName = displayName?.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("EEEE, M/d/yy '@' h:mm a", Locale.getDefault()).format(System.currentTimeMillis())

        val sortOrder = imageDao.nextSortOrder()
        val image = Image(
            fileName = stored.fileName,
            displayName = resolvedDisplayName,
            importedAt = System.currentTimeMillis(),
            sortOrder = sortOrder,
            width = stored.width,
            height = stored.height,
            mimeType = stored.mimeType,
        )

        val imageId = imageDao.insert(image)
        val userTagIds = tagIds.filter { it > 0 }
        if (userTagIds.isNotEmpty()) {
            tagDao.setTagsForImage(imageId, userTagIds.toSet())
        }
    }

    suspend fun rename(imageId: Long, newDisplayName: String) {
        val resolvedDisplayName = newDisplayName.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("EEEE, M/d/yy '@' h:mm a", Locale.getDefault()).format(System.currentTimeMillis())
        val existing = imageDao.queryById(imageId) ?: return
        imageDao.update(existing.copy(displayName = resolvedDisplayName))
    }

    suspend fun delete(imageId: Long) {
        val image = imageDao.queryById(imageId) ?: return
        fileStore.delete(image.fileName)
        imageDao.delete(image)
    }

    suspend fun reorder(imageId: Long, toIndex: Int) {
        val all = imageDao.observeAll().first()
        val current = all.indexOfFirst { it.image.id == imageId }
        if (current < 0 || toIndex !in 0 until all.size) return

        val mutable = all.map { it.image }.toMutableList()
        val item = mutable.removeAt(current)
        mutable.add(toIndex, item)

        val updates = mutable.mapIndexed { index, img ->
            SortOrderUpdate(img.id, index)
        }
        imageDao.updateSortOrders(updates)
    }

    fun observeTags(): Flow<List<app.pjb.reactum.lib.data.entity.Tag>> {
        return tagDao.observeAll()
            .catch { emit(emptyList()) }
            .flowOn(Dispatchers.IO)
    }

    fun observeTagsWithImageCount(): Flow<List<app.pjb.reactum.lib.data.entity.TagWithCount>> {
        return tagDao.observeAllWithImageCount()
            .catch { emit(emptyList()) }
            .flowOn(Dispatchers.IO)
    }

    fun observeTagsWithSmart(): Flow<List<app.pjb.reactum.lib.data.entity.Tag>> =
        tagDao.observeAll()
            .map { userTags -> listOf(SmartTag.ALL.tag, SmartTag.GIFS.tag) + userTags }
            .catch { emit(listOf(SmartTag.ALL.tag, SmartTag.GIFS.tag)) }
            .flowOn(Dispatchers.IO)

    suspend fun getTags(): List<app.pjb.reactum.lib.data.entity.Tag> {
        return tagDao.getAll()
    }

    suspend fun getTagById(id: Long): app.pjb.reactum.lib.data.entity.Tag? {
        return tagDao.getById(id)
    }

    suspend fun insertTag(name: String, color: Int? = null): Long {
        return tagDao.insert(app.pjb.reactum.lib.data.entity.Tag(name = name, color = color))
    }

    suspend fun deleteTag(tagId: Long) {
        val tag = tagDao.getById(tagId) ?: return
        tagDao.delete(tag)
    }

    fun observeSingleWithTags(imageId: Long): Flow<ImageWithTags?> {
        return flow {
            emit(imageDao.observeSingleWithTags(imageId))
        }.catch { emit(null) }.flowOn(Dispatchers.IO)
    }

    suspend fun bulkDelete(imageIds: Set<Long>) {
        withContext(Dispatchers.IO) {
            val images = imageIds.mapNotNull { imageDao.queryById(it) }
            if (images.isNotEmpty()) {
                images.forEach { fileStore.delete(it.fileName) }
                imageDao.bulkDeleteRefs(imageIds.toList())
                imageDao.bulkDelete(images)
            }
        }
    }

    suspend fun bulkAddTag(imageIds: Set<Long>, tagId: Long) {
        withContext(Dispatchers.IO) {
            imageIds.forEach { id ->
                tagDao.insertRefs(
                    listOf(app.pjb.reactum.lib.data.entity.ImageTagCrossRef(id, tagId)),
                )
            }
        }
    }

    suspend fun renameTag(tagId: Long, newName: String) {
        val tag = tagDao.getById(tagId) ?: return
        tagDao.update(tag.copy(name = newName))
    }
}
