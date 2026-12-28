package app.pjb.reactum.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DaoTest {
    private lateinit var db: LibraryDatabase
    private lateinit var imageDao: ImageDao
    private lateinit var tagDao: TagDao
    private lateinit var smartTagDao: SmartTagDao

    @Before
    fun setUp() {
        db =
            Room
                .inMemoryDatabaseBuilder(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    LibraryDatabase::class.java,
                ).allowMainThreadQueries()
                .build()
        imageDao = db.imageDao()
        tagDao = db.tagDao()
        smartTagDao = db.smartTagDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun insertImage(
        name: String,
        position: Int,
        vararg tags: String,
        isAnimated: Boolean = false,
    ): Long = UiTestFixtures.seedImage(db, name, position, tags.toList(), isAnimated = isAnimated)

    private fun junctionCount(): Int =
        db.openHelper.writableDatabase
            .query("SELECT COUNT(*) FROM image_tags")
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }

    @Test
    fun insertAppendsPositionViaMaxPositionPlusOne() =
        runBlocking {
            assertNull(imageDao.maxPosition())
            insertImage("a", position = (imageDao.maxPosition() ?: 0) + 1)
            assertEquals(1, imageDao.maxPosition())
            insertImage("b", position = (imageDao.maxPosition() ?: 0) + 1)
            assertEquals(2, imageDao.maxPosition())
        }

    @Test
    fun observeAllEmitsInPositionOrder() =
        runBlocking {
            insertImage("c", 1)
            insertImage("a", 2)
            insertImage("b", 3)
            val rows = imageDao.observeAll().first()
            assertEquals(listOf("c", "a", "b"), rows.map { it.image.name })
        }

    @Test
    fun searchFiltersByNameSubstring() =
        runBlocking {
            insertImage("cat.png", 1)
            insertImage("dog.png", 2)
            insertImage("bear.png", 3)
            val rows = imageDao.search("cat").first()
            assertEquals(listOf("cat.png"), rows.map { it.image.name })
        }

    @Test
    fun byTagReturnsOnlyTaggedImagesInPositionOrder() =
        runBlocking {
            insertImage("a", 1, "pets")
            insertImage("b", 2)
            insertImage("c", 3, "pets", "funny")
            val rows = imageDao.byTag("pets").first()
            assertEquals(listOf("a", "c"), rows.map { it.image.name })
        }

    @Test
    fun updatePositionsMakesPositionsGapFreeAfterMoveToFront() =
        runBlocking {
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
    fun deleteByIdsCascadesImageTagRows() =
        runBlocking {
            val a = insertImage("a", 1, "pets")
            insertImage("b", 2, "pets")
            assertEquals(2, junctionCount())
            imageDao.deleteByIds(listOf(a))
            assertEquals(1, junctionCount())
            assertNull(imageDao.getById(a))
            assertEquals(1, imageDao.observeAll().first().size)
        }

    @Test
    fun tagRenamePropagatesToByTag() =
        runBlocking {
            val id = insertImage("a", 1, "pets")
            val tag = tagDao.getByName("pets")!!
            tagDao.rename(tag.id, "animals")
            assertEquals(0, imageDao.byTag("pets").first().size)
            assertEquals(listOf("a"), imageDao.byTag("animals").first().map { it.image.name })
            assertEquals(listOf("animals"), tagDao.tagsForImage(id).first())
        }

    @Test
    fun tagDeleteCascadesJunctionRows() =
        runBlocking {
            val a = insertImage("a", 1, "pets", "funny")
            val tag = tagDao.getByName("pets")!!
            tagDao.delete(tag.id)
            assertEquals(1, junctionCount())
            assertEquals(listOf("funny"), tagDao.tagsForImage(a).first())
        }

    @Test
    fun smartTagInsertGetAndObserveAlphabetically() =
        runBlocking {
            smartTagDao.insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            smartTagDao.insert(SmartTagEntity(name = "AAA", predicate = "ANIMATED", params = "{}"))

            val gif = smartTagDao.getByName("GIF")
            assertEquals("GIF", gif?.name)
            assertEquals("ANIMATED", gif?.predicate)
            assertEquals("{}", gif?.params)
            assertNull(smartTagDao.getByName("missing"))
            assertEquals(
                listOf("AAA", "GIF"),
                smartTagDao.observeAll().first().map { it.name },
            )
        }

    @Test
    fun smartTagDuplicateNameIsIgnored() =
        runBlocking {
            val first = smartTagDao.insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            val second = smartTagDao.insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            assertTrue(first > 0)
            assertEquals(-1L, second)
            assertEquals(1, smartTagDao.observeAll().first().size)
        }

    /** Per-smart-tag keyboard visibility (settled spec 2026-12-27): the mutation flips the
     * flag by name, and the provider subselects drop hidden rows from smartTagsCsv while
     * the library-facing queries keep listing the tag. */
    @Test
    fun setHiddenOnKeyboardFlipsFlagAndExcludesFromProviderSubselects() =
        runBlocking {
            smartTagDao.insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            insertImage("anim.gif", position = 1, isAnimated = true)
            insertImage("still.png", position = 2)

            // Visible by default: both provider subselects carry GIF for the animated row.
            assertFalse(smartTagDao.getByName("GIF")!!.hiddenOnKeyboard)
            val animatedId =
                imageDao
                    .pageWithSmartTags(limit = 10, offset = 0)
                    .first { it.image.name == "anim.gif" }
                    .image.id
            assertEquals(
                listOf("GIF"),
                imageDao
                    .pageWithSmartTags(limit = 10, offset = 0)
                    .first {
                        it.image.id ==
                            animatedId
                    }.smartTags,
            )
            assertEquals(listOf("GIF"), imageDao.getByIdWithSmartTags(animatedId)!!.smartTags)

            smartTagDao.setHiddenOnKeyboard("GIF", true)
            assertTrue(smartTagDao.getByName("GIF")!!.hiddenOnKeyboard)
            val hidden = imageDao.pageWithSmartTags(limit = 10, offset = 0)
            assertEquals(emptyList<String>(), hidden.first { it.image.name == "anim.gif" }.smartTags)
            // The image row itself is untouched (chip-only visibility: still under "All").
            assertEquals(2, imageDao.observeAll().first().size)

            // Toggling back restores both provider columns.
            smartTagDao.setHiddenOnKeyboard("GIF", false)
            assertEquals(listOf("GIF"), imageDao.getByIdWithSmartTags(animatedId)!!.smartTags)
            assertEquals(
                listOf("GIF"),
                imageDao.pageWithSmartTags(limit = 10, offset = 0).first { it.image.id == animatedId }.smartTags,
            )
        }

    @Test
    fun byAnimatedReturnsOnlyAnimatedImagesInPositionOrder() =
        runBlocking {
            insertImage("still.png", position = 1)
            insertImage("clip.gif", position = 2, isAnimated = true)
            insertImage("more.gif", position = 3, isAnimated = true)

            val rows = imageDao.byAnimated().first()
            assertEquals(listOf("clip.gif", "more.gif"), rows.map { it.image.name })
        }
}
