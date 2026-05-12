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
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class ImageRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: ImageRepository
    private lateinit var context: android.content.Context

    @Before
    fun setUp() {
        context = org.robolectric.RuntimeEnvironment.getApplication() as android.content.Context
        database = Room.inMemoryDatabaseBuilder(
            context,
            AppDatabase::class.java,
        ).build()
        repository = ImageRepository(context, database)
    }

    @After
    fun tearDown() {
        database.close()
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

        assertNotNull(result)
        assertEquals("Test Image", result.image.displayName)
        assertEquals(1, result.tags.size)
        assertEquals("test", result.tags[0].name)
    }

    @Test
    fun observeSingleWithTags_returnsNullForMissingId() = runBlocking(Dispatchers.IO) {
        val result = database.imageDao().observeSingleWithTags(999L)
        assertNull(result)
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

        repository.bulkDelete(setOf(imageId1, imageId2))

        val remaining = database.imageDao().observeAll()
        assertEquals(0, remaining.size)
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
        assertEquals(0, result1?.tags?.size)
        val result2 = database.imageDao().observeSingleWithTags(imageId2)
        assertEquals(0, result2?.tags?.size)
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

        repository.bulkAddTag(setOf(imageId1, imageId2), tagId)

        val result1 = database.imageDao().observeSingleWithTags(imageId1)
        assertNotNull(result1)
        assertEquals(1, result1.tags.size)
        assertEquals("shared", result1.tags[0].name)
        val result2 = database.imageDao().observeSingleWithTags(imageId2)
        assertNotNull(result2)
        assertEquals(1, result2.tags.size)
        assertEquals("shared", result2.tags[0].name)
    }
}
