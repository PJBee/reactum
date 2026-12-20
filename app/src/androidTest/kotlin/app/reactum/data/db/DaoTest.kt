package app.reactum.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DaoTest {

    private lateinit var db: LibraryDatabase
    private lateinit var imageDao: ImageDao
    private lateinit var tagDao: TagDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LibraryDatabase::class.java,
        ).allowMainThreadQueries().build()
        imageDao = db.imageDao()
        tagDao = db.tagDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertImage(name: String, position: Int, vararg tags: String): Long {
        val id = imageDao.insert(
            ImageEntity(
                name = name,
                relPath = "images/$name",
                mimeType = "image/png",
                widthPx = null,
                heightPx = null,
                sizeBytes = 1L,
                position = position,
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )
        tags.forEach { tag ->
            // insert is IGNORE-on-conflict: -1 means the tag already exists
            val tagId = tagDao.insert(TagEntity(name = tag)).takeIf { it != -1L }
                ?: tagDao.getByName(tag)!!.id
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO image_tags (imageId, tagId) VALUES (?, ?)",
                arrayOf(id, tagId),
            )
        }
        return id
    }

    private fun junctionCount(): Int =
        db.openHelper.writableDatabase
            .query("SELECT COUNT(*) FROM image_tags")
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }

    @Test
    fun insertAppendsPositionViaMaxPositionPlusOne() = runBlocking {
        assertNull(imageDao.maxPosition())
        insertImage("a", position = (imageDao.maxPosition() ?: 0) + 1)
        assertEquals(1, imageDao.maxPosition())
        insertImage("b", position = (imageDao.maxPosition() ?: 0) + 1)
        assertEquals(2, imageDao.maxPosition())
    }

    @Test
    fun observeAllEmitsInPositionOrder() = runBlocking {
        insertImage("c", 1)
        insertImage("a", 2)
        insertImage("b", 3)
        val rows = imageDao.observeAll().first()
        assertEquals(listOf("c", "a", "b"), rows.map { it.image.name })
    }

    @Test
    fun searchFiltersByNameSubstring() = runBlocking {
        insertImage("cat.png", 1)
        insertImage("dog.png", 2)
        insertImage("bear.png", 3)
        val rows = imageDao.search("cat").first()
        assertEquals(listOf("cat.png"), rows.map { it.image.name })
    }

    @Test
    fun byTagReturnsOnlyTaggedImagesInPositionOrder() = runBlocking {
        insertImage("a", 1, "pets")
        insertImage("b", 2)
        insertImage("c", 3, "pets", "funny")
        val rows = imageDao.byTag("pets").first()
        assertEquals(listOf("a", "c"), rows.map { it.image.name })
    }

    @Test
    fun updatePositionsMakesPositionsGapFreeAfterMoveToFront() = runBlocking {
        val a = insertImage("a", 1)
        val b = insertImage("b", 2)
        val c = insertImage("c", 3)
        imageDao.updatePositions(listOf(c to 1, a to 2, b to 3))
        assertEquals(3, imageDao.maxPosition())
        val rows = imageDao.observeAll().first()
        assertEquals(listOf("c", "a", "b"), rows.map { it.image.name })
        assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
    }

    @Test
    fun deleteByIdsCascadesImageTagRows() = runBlocking {
        val a = insertImage("a", 1, "pets")
        insertImage("b", 2, "pets")
        assertEquals(2, junctionCount())
        imageDao.deleteByIds(listOf(a))
        assertEquals(1, junctionCount())
        assertNull(imageDao.getById(a))
        assertEquals(1, imageDao.observeAll().first().size)
    }

    @Test
    fun tagRenamePropagatesToByTag() = runBlocking {
        val id = insertImage("a", 1, "pets")
        val tag = tagDao.getByName("pets")!!
        tagDao.rename(tag.id, "animals")
        assertEquals(0, imageDao.byTag("pets").first().size)
        assertEquals(listOf("a"), imageDao.byTag("animals").first().map { it.image.name })
        assertEquals(listOf("animals"), tagDao.tagsForImage(id).first())
    }

    @Test
    fun tagDeleteCascadesJunctionRows() = runBlocking {
        val a = insertImage("a", 1, "pets", "funny")
        val tag = tagDao.getByName("pets")!!
        tagDao.delete(tag.id)
        assertEquals(1, junctionCount())
        assertEquals(listOf("funny"), tagDao.tagsForImage(a).first())
    }
}