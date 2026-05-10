package app.pjb.reactum.lib.data.repository

import android.content.Context
import android.net.Uri
import app.pjb.reactum.lib.data.dao.ImageDao
import app.pjb.reactum.lib.data.dao.TagDao
import app.pjb.reactum.lib.data.db.AppDatabase
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.ImageWithTags
import app.pjb.reactum.lib.data.store.ImageFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class ImageRepository(
    context: Context,
) {
    private val db: AppDatabase = AppDatabase.build(context)
    private val imageDao: ImageDao = db.imageDao()
    private val tagDao: TagDao = db.tagDao()
    private val fileStore = ImageFileStore(context)

    fun observeAll(): Flow<List<ImageWithTags>> {
        return imageDao.observeAll()
            .catch { emit(emptyList()) }
            .flowOn(Dispatchers.IO)
    }

    fun observeForTags(tagIds: Set<Long>): Flow<List<ImageWithTags>> {
        return if (tagIds.isEmpty()) {
            observeAll()
        } else {
            imageDao.imagesForTagsAny(tagIds)
                .catch { emit(emptyList()) }
                .flowOn(Dispatchers.IO)
        }
    }

    suspend fun import(
        source: Uri,
        displayName: String? = null,
        tagIds: Set<Long> = emptySet(),
    ) = withContext(NonCancellable) {
        val stored = fileStore.import(source)
        val resolvedDisplayName = displayName?.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("EEEE, M/d/yy '@' h:mm a", Locale.getDefault()).format(System.currentTimeMillis())

        val image = Image(
            fileName = stored.fileName,
            displayName = resolvedDisplayName,
            importedAt = System.currentTimeMillis(),
            sortOrder = imageDao.nextSortOrder(),
            width = stored.width,
            height = stored.height,
            mimeType = stored.mimeType,
        )

        withContext(Dispatchers.IO) {
            db.runInTransaction {
                val imageId = imageDao.insert(image)
                if (tagIds.isNotEmpty()) {
                    tagDao.setTagsForImage(imageId, tagIds)
                }
            }
        }
    }

    suspend fun rename(imageId: Long, newDisplayName: String) {
        val resolvedDisplayName = newDisplayName.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("EEEE, M/d/yy '@' h:mm a", Locale.getDefault()).format(System.currentTimeMillis())
        val existing = imageDao.queryById(imageId) ?: return
        imageDao.update(existing.copy(displayName = resolvedDisplayName))
    }

    suspend fun delete(imageId: Long) = withContext(NonCancellable) {
        withContext(Dispatchers.IO) {
            db.runInTransaction {
                val image = imageDao.queryById(imageId) ?: return@runInTransaction
                fileStore.delete(image.fileName)
                imageDao.delete(image)
            }
        }
    }

    suspend fun reorder(imageId: Long, toIndex: Int) {
        val all = imageDao.observeAll().first()
        val current = all.indexOfFirst { it.image.id == imageId }
        if (current < 0 || toIndex !in 0 until all.size) return

        val mutable = all.map { it.image }.toMutableList()
        val item = mutable.removeAt(current)
        mutable.add(toIndex, item)

        val updates = mutable.mapIndexed { index, img ->
            ImageDao.SortOrderUpdate(img.id, index)
        }
        imageDao.updateSortOrders(updates)
    }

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
}
