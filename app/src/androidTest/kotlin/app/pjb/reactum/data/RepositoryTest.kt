package app.pjb.reactum.data

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.SmartTagEntity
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
import java.io.File

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var storage: ImageStorage
    private lateinit var repository: LibraryRepository
    private val seededUris = mutableListOf<Uri>()

    @Before
    fun setUp() {
        db =
            Room
                .inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        storage = ImageStorage(context)
        repository = LibraryRepository(context, storage, db.imageDao(), db.tagDao(), db.smartTagDao(), db)
    }

    @After
    fun tearDown() {
        seededUris.forEach { context.contentResolver.delete(it, null, null) }
        db.close()
    }

    /** Seeds a real 2x3 PNG into MediaStore and tracks it for cleanup. */
    private fun seedMediaStore(name: String = "seed.png"): Uri =
        UiTestFixtures.seedMediaStore(context, name).also { seededUris += it }

    @Test
    fun importCopiesBytesAndInsertsRowAfterMaxPosition() =
        runBlocking {
            val uri = seedMediaStore()
            val ids = repository.import(listOf(uri))
            assertEquals(1, ids.size)
            val row = db.imageDao().getById(ids.first())!!
            assertEquals(1, row.position)
            assertEquals("image/png", row.mimeType)
            val file = File(context.filesDir, row.relPath)
            assertTrue(file.exists())
            assertEquals(2, row.widthPx)
            assertEquals(3, row.heightPx)
            assertEquals(file.length(), row.sizeBytes)
        }

    @Test
    fun importAssignsSequentialPositionsForMultiUriList() =
        runBlocking {
            val uris = List(3) { seedMediaStore("seed-$it.png") }
            val ids = repository.import(uris)
            val rows = db.imageDao().observeAll().first()
            assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
            assertEquals(ids, rows.map { it.image.id })
        }

    @Test
    fun deleteRemovesDbRowsAndFiles() =
        runBlocking {
            val uris = List(2) { seedMediaStore("seed-$it.png") }
            val ids = repository.import(uris)
            val relPaths = ids.map { db.imageDao().getById(it)!!.relPath }
            repository.delete(listOf(ids.first()))
            assertNull(db.imageDao().getById(ids.first()))
            assertFalse(File(context.filesDir, relPaths.first()).exists())
            assertTrue(File(context.filesDir, relPaths.last()).exists())
        }

    @Test
    fun reorderPersistsGapFreePositions() =
        runBlocking {
            val uris = List(3) { seedMediaStore("seed-$it.png") }
            val ids = repository.import(uris)
            repository.reorder(listOf(ids[2], ids[0], ids[1]))
            val rows = db.imageDao().observeAll().first()
            assertEquals(listOf(ids[2], ids[0], ids[1]), rows.map { it.image.id })
            assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
        }

    @Test
    fun setTagsCreatesTagsOnTheFly() =
        runBlocking {
            val id = repository.import(listOf(seedMediaStore())).first()
            repository.setTags(id, listOf("pets", "funny"))
            assertEquals(
                listOf("funny", "pets"),
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name },
            )
            assertEquals(listOf("funny", "pets"), db.tagDao().tagsForImage(id).first())
        }

    @Test
    fun setTagsRejectsReservedSmartTagName() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            val id = repository.import(listOf(seedMediaStore())).first()
            repository.setTags(id, listOf("GIF", "pets"))
            assertEquals(listOf("pets"), db.tagDao().tagsForImage(id).first())
            assertNull(db.tagDao().getByName("GIF"))
        }

    @Test
    fun renameTagToReservedSmartTagNameIsIgnored() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            val id = repository.import(listOf(seedMediaStore())).first()
            repository.setTags(id, listOf("pets"))
            val tag = db.tagDao().getByName("pets")!!
            repository.renameTag(tag.id, "GIF")
            assertEquals("pets", db.tagDao().getByName("pets")?.name)
            assertNull(db.tagDao().getByName("GIF"))
        }

    @Test
    fun byTagSmartTagFiltersAnimatedImagesOnly() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            UiTestFixtures.seedImage(db, "still.png", position = 1)
            UiTestFixtures.seedImage(db, "clip.gif", position = 2, isAnimated = true)
            val rows = repository.byTag("GIF").first()
            assertEquals(listOf("clip.gif"), rows.map { it.image.name })
        }

    @Test
    fun byTagManualTagUnchangedWhenSmartTagsExist() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            UiTestFixtures.seedImage(db, "a.png", position = 1, tags = listOf("pets"))
            UiTestFixtures.seedImage(db, "b.gif", position = 2, isAnimated = true)
            val rows = repository.byTag("pets").first()
            assertEquals(listOf("a.png"), rows.map { it.image.name })
        }

    @Test
    fun observeAllTagsUnifiedPutsSmartTagsFirstAlphabetically() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "ZED", predicate = "ANIMATED", params = "{}"))
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            UiTestFixtures.seedImage(db, "a.png", position = 1, tags = listOf("zeta", "alpha"))
            // Animated row so the ANIMATED smart tags have a match and survive the default
            // zero-match filter (observeAllTagsUnified hides smart tags that match nothing).
            UiTestFixtures.seedImage(db, "anim.gif", position = 2, isAnimated = true)
            val tags = repository.observeAllTagsUnified().first()
            assertEquals(listOf("GIF", "ZED", "alpha", "zeta"), tags.map { it.name })
            assertEquals(
                listOf(UnifiedTag.Kind.Smart, UnifiedTag.Kind.Smart, UnifiedTag.Kind.Manual, UnifiedTag.Kind.Manual),
                tags.map { it.kind },
            )
        }
}
