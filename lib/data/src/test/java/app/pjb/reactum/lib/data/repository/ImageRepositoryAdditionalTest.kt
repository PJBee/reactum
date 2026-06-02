// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.lib.data.repository

import androidx.room.Room
import app.pjb.reactum.lib.data.db.AppDatabase
import app.pjb.reactum.lib.data.entity.Image
import app.pjb.reactum.lib.data.entity.Tag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ImageRepositoryAdditionalTest : KoinTest {

    private lateinit var database: AppDatabase
    private lateinit var context: android.content.Context
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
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
        Dispatchers.resetMain()
    }

    @Test
    fun `rename updates displayName`() = runBlocking(Dispatchers.IO) {
        val imageId = database.imageDao().insert(
            Image(
                fileName = "test.jpg", displayName = "Old Name",
                importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg",
            ),
        )

        val repo = get<ImageRepository>()
        repo.rename(imageId, "New Name")

        val result = database.imageDao().queryById(imageId)
        assertNotNull(result)
        assertEquals("New Name", result.displayName)
    }

    @Test
    fun `rename with blank name uses default format`() = runBlocking(Dispatchers.IO) {
        val imageId = database.imageDao().insert(
            Image(
                fileName = "test.jpg", displayName = "Old",
                importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg",
            ),
        )

        val repo = get<ImageRepository>()
        repo.rename(imageId, "   ")

        val result = database.imageDao().queryById(imageId)
        assertNotNull(result)
        assertTrue(result.displayName.length > 5)
    }

    @Test
    fun `rename on non-existent image does nothing`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        repo.rename(999L, "New Name")
        // Should not throw
    }

    @Test
    fun `delete removes image from dao`() = runBlocking(Dispatchers.IO) {
        val imageId = database.imageDao().insert(
            Image(
                fileName = "to-delete.jpg", displayName = "Delete Me",
                importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg",
            ),
        )

        val repo = get<ImageRepository>()
        repo.delete(imageId)

        val result = database.imageDao().queryById(imageId)
        assertNull(result)
    }

    @Test
    fun `delete on non-existent image does nothing`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        repo.delete(999L)
        // Should not throw
    }

    @Test
    fun `reorder updates sort orders correctly`() = runBlocking(Dispatchers.IO) {
        val id1 = database.imageDao().insert(
            Image(fileName = "a.jpg", displayName = "A", importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )
        val id2 = database.imageDao().insert(
            Image(fileName = "b.jpg", displayName = "B", importedAt = System.currentTimeMillis(), sortOrder = 1,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )
        val id3 = database.imageDao().insert(
            Image(fileName = "c.jpg", displayName = "C", importedAt = System.currentTimeMillis(), sortOrder = 2,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )

        val repo = get<ImageRepository>()
        repo.reorder(id1, 2)

        val all = database.imageDao().observeAll()
        assertEquals(3, all.size)
        assertEquals(id2, all[0].image.id)
        assertEquals(id3, all[1].image.id)
        assertEquals(id1, all[2].image.id)
    }

    @Test
    fun `reorder with single image does nothing`() = runBlocking(Dispatchers.IO) {
        val id1 = database.imageDao().insert(
            Image(fileName = "a.jpg", displayName = "A", importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )

        val repo = get<ImageRepository>()
        repo.reorder(id1, 0)

        val all = database.imageDao().observeAll()
        assertEquals(1, all.size)
        assertEquals(id1, all[0].image.id)
    }

    @Test
    fun `observeTags returns all tags ordered by name`() = runBlocking(Dispatchers.IO) {
        database.tagDao().insert(Tag(name = "zebra"))
        database.tagDao().insert(Tag(name = "alpha"))
        database.tagDao().insert(Tag(name = "middle"))

        val repo = get<ImageRepository>()
        val tags = repo.observeTags().first()

        assertEquals(3, tags.size)
        assertEquals("alpha", tags[0].name)
        assertEquals("middle", tags[1].name)
        assertEquals("zebra", tags[2].name)
    }

    @Test
    fun `getTagById returns tag when exists`() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "found"))

        val repo = get<ImageRepository>()
        val tag = repo.getTagById(tagId)

        assertNotNull(tag)
        assertEquals("found", tag.name)
    }

    @Test
    fun `getTagById returns null when not found`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        val tag = repo.getTagById(999L)
        assertNull(tag)
    }

    @Test
    fun `insertTag returns new tag id`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        val id = repo.insertTag("new-tag", 0xFF00FF00.toInt())

        assertTrue(id > 0)
        val tag = database.tagDao().getById(id)
        assertNotNull(tag)
        assertEquals("new-tag", tag.name)
    }

    @Test
    fun `deleteTag removes the tag`() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "to-delete"))

        val repo = get<ImageRepository>()
        repo.deleteTag(tagId)

        val tag = database.tagDao().getById(tagId)
        assertNull(tag)
    }

    @Test
    fun `deleteTag on non-existent tag does nothing`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        repo.deleteTag(999L)
        // Should not throw
    }

    @Test
    fun `renameTag updates tag name`() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "old-name"))

        val repo = get<ImageRepository>()
        repo.renameTag(tagId, "new-name")

        val tag = database.tagDao().getById(tagId)
        assertNotNull(tag)
        assertEquals("new-name", tag.name)
    }

    @Test
    fun `renameTag on non-existent tag does nothing`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        repo.renameTag(999L, "new-name")
        // Should not throw
    }

    @Test
    fun `observeForTags returns all images when tagIds is empty`() = runBlocking(Dispatchers.IO) {
        database.imageDao().insert(
            Image(fileName = "a.jpg", displayName = "A", importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )
        database.imageDao().insert(
            Image(fileName = "b.jpg", displayName = "B", importedAt = System.currentTimeMillis(), sortOrder = 1,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )

        val repo = get<ImageRepository>()
        val result = repo.observeForTags(emptySet()).first()

        assertEquals(2, result.size)
    }

    @Test
    fun `observeForTags filters images by tag`() = runBlocking(Dispatchers.IO) {
        val tagId = database.tagDao().insert(Tag(name = "tag-a"))
        val imageId1 = database.imageDao().insert(
            Image(fileName = "a.jpg", displayName = "A", importedAt = System.currentTimeMillis(), sortOrder = 0,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )
        database.imageDao().insert(
            Image(fileName = "b.jpg", displayName = "B", importedAt = System.currentTimeMillis(), sortOrder = 1,
                width = 100, height = 100, mimeType = "image/jpeg"),
        )
        database.tagDao().setTagsForImage(imageId1, setOf(tagId))

        val repo = get<ImageRepository>()
        val result = repo.observeForTags(setOf(tagId)).first()

        assertEquals(1, result.size)
        assertEquals(imageId1, result[0].image.id)
    }

    @Test
    fun `observeSingleWithTags returns null via flow for missing image`() = runBlocking(Dispatchers.IO) {
        val repo = get<ImageRepository>()
        val result = repo.observeSingleWithTags(999L).first()
        assertNull(result)
    }
}
