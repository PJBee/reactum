package app.pjb.reactum.data.source

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.core.SourceQuery
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalLibrarySourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var repository: LibraryRepository
    private lateinit var source: LocalLibrarySource
    private val seededUris = mutableListOf<Uri>()

    @Before
    fun setUp() {
        db =
            Room
                .inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val storage = ImageStorage(context)
        repository = LibraryRepository(context, storage, db.imageDao(), db.tagDao(), db.smartTagDao())
        source = LocalLibrarySource(repository)
    }

    @After
    fun tearDown() {
        seededUris.forEach { context.contentResolver.delete(it, null, null) }
        db.close()
    }

    private fun seedMediaStore(name: String): Uri =
        UiTestFixtures.seedMediaStore(context, name).also { seededUris += it }

    @Test
    fun queryMapsEntityToMetaWithLocalSourceId() =
        runBlocking {
            repository.setTags(repository.import(listOf(seedMediaStore("a.png"))).first(), listOf("pets"))
            val metas = source.query(SourceQuery())
            assertEquals(1, metas.size)
            val meta = metas.first()
            assertEquals("local", meta.sourceId)
            assertEquals("1", meta.refId)
            assertEquals("a.png", meta.name)
            assertEquals("image/png", meta.mimeType)
            assertEquals(listOf("pets"), meta.tags)
            assertEquals(2, meta.widthPx)
            assertEquals(3, meta.heightPx)
        }

    @Test
    fun resolveReturnsPayloadWithRowMimeType() =
        runBlocking {
            val id = repository.import(listOf(seedMediaStore("a.png"))).first()
            val payload = source.resolve(id.toString())
            assertEquals(id.toString(), payload?.refId)
            assertEquals("image/png", payload?.mimeType)
            assertEquals(null, source.resolve("999"))
        }

    @Test
    fun queryAppliesLimit() =
        runBlocking {
            val uris = List(3) { seedMediaStore("seed-$it.png") }
            repository.import(uris)
            assertEquals(2, source.query(SourceQuery(limit = 2)).size)
        }
}
