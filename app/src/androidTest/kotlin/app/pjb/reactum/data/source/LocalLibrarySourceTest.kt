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
import app.pjb.reactum.data.db.SmartTagEntity
import app.pjb.reactum.data.db.SmartTagPredicate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Base64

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
        repository = LibraryRepository(context, storage, db.imageDao(), db.tagDao(), db.smartTagDao(), db)
        source = LocalLibrarySource(repository)
    }

    @After
    fun tearDown() {
        seededUris.forEach { context.contentResolver.delete(it, null, null) }
        db.close()
    }

    private fun seedMediaStore(
        name: String,
        bytes: ByteArray? = null,
    ): Uri = UiTestFixtures.seedMediaStore(context, name, bytes).also { seededUris += it }

    @Test
    fun queryMapsEntityToMetaWithLocalSourceId() =
        runBlocking {
            repository.setTags(repository.import(listOf(seedMediaStore("a.png"))).importedIds.first(), listOf("pets"))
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
            val id = repository.import(listOf(seedMediaStore("a.png"))).importedIds.first()
            val payload = source.resolve(id.toString())
            assertEquals(id.toString(), payload?.refId)
            assertEquals("image/png", payload?.mimeType)
            assertEquals(null, source.resolve("999"))
        }

    @Test
    fun queryAppliesLimit() =
        runBlocking {
            // Content-distinct fixtures: identical bytes are deduped on import by design.
            val uris =
                listOf(
                    seedMediaStore("seed-0.png", Base64.getDecoder().decode(UiTestFixtures.TEST_PNG_BASE64)),
                    seedMediaStore("seed-1.png", Base64.getDecoder().decode(UiTestFixtures.TEST_GIF_STATIC_BASE64)),
                    seedMediaStore("seed-2.png", Base64.getDecoder().decode(UiTestFixtures.TEST_WEBP_STATIC_BASE64)),
                )
            repository.import(uris)
            assertEquals(2, source.query(SourceQuery(limit = 2)).size)
        }

    /** Smart-tag filtering routes through the criteria query: GIF matches animated rows only,
     *  never static ones; manual-tag filtering is unchanged (junction rows). */
    @Test
    fun smartTagFilterMatchesAnimatedRowsOnly() =
        runBlocking {
            // A fresh in-memory DB has no smart_tags rows (LibraryStartup seeds them in production);
            // insert the built-in GIF smart tag so byTag routes the name to the ANIMATED criteria.
            db
                .smartTagDao()
                .insert(
                    SmartTagEntity(
                        name = "GIF",
                        predicate = SmartTagPredicate.ANIMATED.name,
                        params = "{}",
                    ),
                )
            UiTestFixtures.seedImage(db, "animated.gif", 1, isAnimated = true)
            UiTestFixtures.seedImage(db, "static.png", 2, isAnimated = false)

            val gif = source.query(SourceQuery(tags = listOf("GIF")))
            assertEquals(listOf("animated.gif"), gif.map { it.name })

            // Unfiltered query still returns both rows.
            assertEquals(2, source.query(SourceQuery()).size)

            // Manual-tag filtering unchanged: a junction tag matches only its tagged row.
            UiTestFixtures.seedImage(db, "manual.png", 3, tags = listOf("pets"))
            val pets = source.query(SourceQuery(tags = listOf("pets")))
            assertEquals(listOf("manual.png"), pets.map { it.name })
        }
}
