// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.repository

import androidx.room.Room
import app.pjb.reactum.lib.data.db.AppDatabase
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.Tag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.get
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ImageRepositoryTest : KoinTest {

    private lateinit var database: AppDatabase
    private lateinit var context: android.content.Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication() as android.content.Context
        database = Room.inMemoryDatabaseBuilder(
            context,
            AppDatabase::class.java,
        ).build()

        startKoin {
            modules(module {
                single { database }
                single { ImageRepository(context, db = database) }
            })
        }
    }

    @After
    fun tearDown() {
        database.close()
        stopKoin()
    }

    @Test
    fun observeSingleWithTags_returnsCorrectData() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "test"))
        val imageId = database.imageDao().insert(
            Image(
                fileName = "test.jpg",
                displayName = "Test Image",
                importedAt = System.currentTimeMillis(),
                sortOrder = 0,
                width = 100,
                height = 100,
                mimeType = "image/jpeg",
            ),
        )
        database.tagDao().setTagsForImage(imageId, setOf(tagId))

        val result = database.imageDao().observeSingleWithTags(imageId)

        kotlin.test.assertNotNull(result)
        kotlin.test.assertEquals("Test Image", result.image.displayName)
        kotlin.test.assertEquals(1, result.tags.size)
        kotlin.test.assertEquals("test", result.tags[0].name)
    }

    @Test
    fun observeSingleWithTags_returnsNullForMissingId() = runBlocking(Dispatchers.IO) {
        val result = database.imageDao().observeSingleWithTags(999L)
        kotlin.test.assertNull(result)
    }

    @Test
    fun bulkDelete_deletesImagesAndFileEntries() = runBlocking(Dispatchers.IO) {
        val image1 = Image(
            fileName = "file1.jpg",
            displayName = "Image 1",
            importedAt = System.currentTimeMillis(),
            sortOrder = 0,
            width = 100,
            height = 100,
            mimeType = "image/jpeg",
        )
        val image2 = Image(
            fileName = "file2.jpg",
            displayName = "Image 2",
            importedAt = System.currentTimeMillis(),
            sortOrder = 1,
            width = 100,
            height = 100,
            mimeType = "image/jpeg",
        )
        val imageId1 = database.imageDao().insert(image1)
        val imageId2 = database.imageDao().insert(image2)

        val repository = get<ImageRepository>()
        repository.bulkDelete(setOf(imageId1, imageId2))

        val remaining = database.imageDao().observeAll()
        kotlin.test.assertEquals(0, remaining.size)
    }

    @Test
    fun bulkDeleteRefs_deletesImageTagRefs() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "tag1"))
        val image1 = Image(
            fileName = "f1.jpg",
            displayName = "Img1",
            importedAt = System.currentTimeMillis(),
            sortOrder = 0,
            width = 100,
            height = 100,
            mimeType = "image/jpeg",
        )
        val image2 = Image(
            fileName = "f2.jpg",
            displayName = "Img2",
            importedAt = System.currentTimeMillis(),
            sortOrder = 1,
            width = 100,
            height = 100,
            mimeType = "image/jpeg",
        )
        val imageId1 = database.imageDao().insert(image1)
        val imageId2 = database.imageDao().insert(image2)
        database.tagDao().setTagsForImage(imageId1, setOf(tagId))
        database.tagDao().setTagsForImage(imageId2, setOf(tagId))

        database.imageDao().bulkDeleteRefs(listOf(imageId1, imageId2))

        val result1 = database.imageDao().observeSingleWithTags(imageId1)
        kotlin.test.assertEquals(0, result1?.tags?.size)
        val result2 = database.imageDao().observeSingleWithTags(imageId2)
        kotlin.test.assertEquals(0, result2?.tags?.size)
    }

    @Test
    fun bulkAddTag_addsTagCrossRefs() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "shared"))
        val image1 = Image(
            fileName = "a.jpg",
            displayName = "A",
            importedAt = System.currentTimeMillis(),
            sortOrder = 0,
            width = 100,
            height = 100,
            mimeType = "image/jpeg",
        )
        val image2 = Image(
            fileName = "b.jpg",
            displayName = "B",
            importedAt = System.currentTimeMillis(),
            sortOrder = 1,
            width = 100,
            height = 100,
            mimeType = "image/jpeg",
        )
        val imageId1 = database.imageDao().insert(image1)
        val imageId2 = database.imageDao().insert(image2)

        val repository = get<ImageRepository>()
        repository.bulkAddTag(setOf(imageId1, imageId2), tagId)

        val result1 = database.imageDao().observeSingleWithTags(imageId1)
        kotlin.test.assertNotNull(result1)
        kotlin.test.assertEquals(1, result1.tags.size)
        kotlin.test.assertEquals("shared", result1.tags[0].name)
        val result2 = database.imageDao().observeSingleWithTags(imageId2)
        kotlin.test.assertNotNull(result2)
        kotlin.test.assertEquals(1, result2.tags.size)
        kotlin.test.assertEquals("shared", result2.tags[0].name)
    }
}
