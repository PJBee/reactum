package app.reactum.data

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.data.db.ImageDao
import app.reactum.data.db.LibraryDatabase
import app.reactum.data.db.TagDao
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
        db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
            .allowMainThreadQueries().build()
        storage = ImageStorage(context)
        repository = LibraryRepository(context, storage, db.imageDao(), db.tagDao())
    }

    @After
    fun tearDown() {
        seededUris.forEach { context.contentResolver.delete(it, null, null) }
        db.close()
    }

    /** Seeds a real 2x3 PNG into MediaStore (no permissions needed on API 29+) and returns its content URI. */
    private fun seedMediaStore(name: String = "seed.png"): Uri {
        val bitmap = Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888)
        val bytes = bitmap.compressToPng()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver
            .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        seededUris += uri
        return uri
    }

    @Test
    fun importCopiesBytesAndInsertsRowAfterMaxPosition() = runBlocking {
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
    fun importAssignsSequentialPositionsForMultiUriList() = runBlocking {
        val uris = List(3) { seedMediaStore("seed-$it.png") }
        val ids = repository.import(uris)
        val rows = db.imageDao().observeAll().first()
        assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
        assertEquals(ids, rows.map { it.image.id })
    }

    @Test
    fun deleteRemovesDbRowsAndFiles() = runBlocking {
        val uris = List(2) { seedMediaStore("seed-$it.png") }
        val ids = repository.import(uris)
        val relPaths = ids.map { db.imageDao().getById(it)!!.relPath }
        repository.delete(listOf(ids.first()))
        assertNull(db.imageDao().getById(ids.first()))
        assertFalse(File(context.filesDir, relPaths.first()).exists())
        assertTrue(File(context.filesDir, relPaths.last()).exists())
    }

    @Test
    fun reorderPersistsGapFreePositions() = runBlocking {
        val uris = List(3) { seedMediaStore("seed-$it.png") }
        val ids = repository.import(uris)
        repository.reorder(listOf(ids[2], ids[0], ids[1]))
        val rows = db.imageDao().observeAll().first()
        assertEquals(listOf(ids[2], ids[0], ids[1]), rows.map { it.image.id })
        assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
    }

    @Test
    fun setTagsCreatesTagsOnTheFly() = runBlocking {
        val id = repository.import(listOf(seedMediaStore())).first()
        repository.setTags(id, listOf("pets", "funny"))
        assertEquals(listOf("funny", "pets"), db.tagDao().observeAll().first().map { it.name })
        assertEquals(listOf("funny", "pets"), db.tagDao().tagsForImage(id).first())
    }
}

private fun Bitmap.compressToPng(): ByteArray =
    java.io.ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()