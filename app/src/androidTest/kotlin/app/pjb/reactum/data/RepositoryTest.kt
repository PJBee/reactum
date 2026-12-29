package app.pjb.reactum.data

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.TagCreateResult
import app.pjb.reactum.data.db.ImageEntity
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.SmartTagEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Base64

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

    /** Seeds a real image into MediaStore (default 2x3 PNG) and tracks it for cleanup. */
    private fun seedMediaStore(
        name: String = "seed.png",
        bytes: ByteArray? = null,
    ): Uri = UiTestFixtures.seedMediaStore(context, name, bytes).also { seededUris += it }

    // Content-distinct fixtures: identical bytes are deduped on import by design, so
    // multi-image tests must seed different payloads.
    private val pngBytes: ByteArray by lazy { Base64.getDecoder().decode(UiTestFixtures.TEST_PNG_BASE64) }
    private val gifStaticBytes: ByteArray by lazy { Base64.getDecoder().decode(UiTestFixtures.TEST_GIF_STATIC_BASE64) }
    private val webpStaticBytes: ByteArray by lazy {
        Base64.getDecoder().decode(
            UiTestFixtures.TEST_WEBP_STATIC_BASE64,
        )
    }

    @Test
    fun importCopiesBytesAndInsertsRowAfterMaxPosition() =
        runBlocking {
            val uri = seedMediaStore()
            val outcome = repository.import(listOf(uri))
            assertEquals(1, outcome.importedIds.size)
            val row = db.imageDao().getById(outcome.importedIds.first())!!
            assertEquals(1, row.position)
            assertEquals("image/png", row.mimeType)
            val file = File(context.filesDir, row.relPath)
            assertTrue(file.exists())
            assertEquals(2, row.widthPx)
            assertEquals(3, row.heightPx)
            assertEquals(file.length(), row.sizeBytes)
            assertNotNull("import computes the content hash", row.contentHash)
        }

    @Test
    fun importAssignsSequentialPositionsForMultiUriList() =
        runBlocking {
            val uris =
                listOf(
                    seedMediaStore("seed-0.png", pngBytes),
                    seedMediaStore("seed-1.png", gifStaticBytes),
                    seedMediaStore("seed-2.png", webpStaticBytes),
                )
            val outcome = repository.import(uris)
            val rows = db.imageDao().observeAll().first()
            assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
            assertEquals(outcome.importedIds, rows.map { it.image.id })
        }

    @Test
    fun deleteRemovesDbRowsAndFiles() =
        runBlocking {
            val uris =
                listOf(
                    seedMediaStore("seed-0.png", pngBytes),
                    seedMediaStore("seed-1.png", gifStaticBytes),
                )
            val ids = repository.import(uris).importedIds
            val relPaths = ids.map { db.imageDao().getById(it)!!.relPath }
            repository.delete(listOf(ids.first()))
            assertNull(db.imageDao().getById(ids.first()))
            assertFalse(File(context.filesDir, relPaths.first()).exists())
            assertTrue(File(context.filesDir, relPaths.last()).exists())
        }

    @Test
    fun reorderPersistsGapFreePositions() =
        runBlocking {
            val uris =
                listOf(
                    seedMediaStore("seed-0.png", pngBytes),
                    seedMediaStore("seed-1.png", gifStaticBytes),
                    seedMediaStore("seed-2.png", webpStaticBytes),
                )
            val ids = repository.import(uris).importedIds
            repository.reorder(listOf(ids[2], ids[0], ids[1]))
            val rows = db.imageDao().observeAll().first()
            assertEquals(listOf(ids[2], ids[0], ids[1]), rows.map { it.image.id })
            assertEquals(listOf(1, 2, 3), rows.map { it.image.position })
        }

    @Test
    fun setTagsCreatesTagsOnTheFly() =
        runBlocking {
            val id = repository.import(listOf(seedMediaStore())).importedIds.first()
            repository.setTags(id, listOf("pets", "funny"))
            // Settled tag-manager spec: the unified listing follows the persisted manual
            // order (insertion order here), not alphabetical.
            assertEquals(
                listOf("pets", "funny"),
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name },
            )
            // tagsForImage follows the SAME persisted order (tags.sortOrder), not alphabetical.
            assertEquals(listOf("pets", "funny"), db.tagDao().tagsForImage(id).first())
        }

    /** Settled spec decision 5: ONE repository entry point with trim/non-empty/
     * case-insensitive-dup validation, shared by every creation path. */
    @Test
    fun createTagTrimsRejectsBlankAndDuplicatesCaseInsensitively() =
        runBlocking {
            val created = repository.createTag("  Pets  ")
            assertTrue(created is TagCreateResult.Created)
            assertEquals("Pets", (created as TagCreateResult.Created).tag.name)

            // Trim happens before the dup check: "PETS" and "pets" collide.
            val dup = repository.createTag("PETS")
            assertTrue(dup is TagCreateResult.Duplicate)
            assertEquals("Pets", (dup as TagCreateResult.Duplicate).existingName)

            assertTrue(repository.createTag("   ") is TagCreateResult.Blank)
            assertTrue(repository.createTag("") is TagCreateResult.Blank)
        }

    /** Appending: new tags land at max(sortOrder)+1, so insertion order == listing order. */
    @Test
    fun createTagAppendsAndReorderTagsRenumber() =
        runBlocking {
            repository.createTag("one")
            repository.createTag("two")
            repository.createTag("three")
            assertEquals(
                listOf("one", "two", "three"),
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name },
            )
            val ids =
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.id }
            repository.reorderTags(listOf(ids[2], ids[0], ids[1]))
            assertEquals(
                listOf("three", "one", "two"),
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name },
            )
        }

    @Test
    fun setTagsRejectsReservedSmartTagName() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            val id = repository.import(listOf(seedMediaStore())).importedIds.first()
            repository.setTags(id, listOf("GIF", "pets"))
            assertEquals(listOf("pets"), db.tagDao().tagsForImage(id).first())
            assertNull(db.tagDao().getByName("GIF"))
        }

    /** Rename carries the SAME invariants as create (unique index on name would otherwise
     * throw): reserved smart name (case-insensitive), duplicate, blank — all rejected. */
    @Test
    fun renameTagToReservedSmartTagNameIsIgnored() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            val id = repository.import(listOf(seedMediaStore())).importedIds.first()
            repository.setTags(id, listOf("pets"))
            val tag = db.tagDao().getByName("pets")!!
            val result = repository.renameTag(tag.id, "gIf")
            assertTrue(result is TagCreateResult.Reserved)
            assertEquals("pets", db.tagDao().getByName("pets")?.name)
            assertNull(db.tagDao().getByName("GIF"))
        }

    @Test
    fun renameTagRejectsBlankAndCaseInsensitiveDuplicateOfAnotherTag() =
        runBlocking {
            val id = repository.import(listOf(seedMediaStore())).importedIds.first()
            repository.setTags(id, listOf("pets", "funny"))
            val pets = db.tagDao().getByName("pets")!!
            assertTrue(repository.renameTag(pets.id, "   ") is TagCreateResult.Blank)
            val dup = repository.renameTag(pets.id, "FUNNY")
            assertTrue(dup is TagCreateResult.Duplicate)
            assertEquals("funny", (dup as TagCreateResult.Duplicate).existingName)
            // Own-name with different case is a rename (case change), not a duplicate; trim applies.
            assertTrue(repository.renameTag(pets.id, " PETS ") is TagCreateResult.Created)
            assertEquals("PETS", db.tagDao().getById(pets.id)?.name)
            assertTrue(repository.renameTag(pets.id, " critters ") is TagCreateResult.Created)
            // junctions survive the rename; order still persisted (pets first).
            assertEquals(listOf("critters", "funny"), db.tagDao().tagsForImage(id).first())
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

    /** Per-smart-tag keyboard visibility (settled spec 2026-12-27): the toggle persists on
     * the entity; the management/unified listing keeps the hidden tag, while the
     * keyboard-surface listing ([LibraryRepository.observeKeyboardVisibleTagNames] — the
     * preview drawer's source) drops it. Manual tags are never affected. */
    @Test
    fun setSmartTagHiddenOnKeyboardDropsTagFromKeyboardListingOnly() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            UiTestFixtures.seedImage(db, "a.png", position = 1, tags = listOf("zeta"))
            UiTestFixtures.seedImage(db, "anim.gif", position = 2, isAnimated = true)

            repository.setSmartTagHiddenOnKeyboard("GIF", true)
            assertTrue(db.smartTagDao().getByName("GIF")!!.hiddenOnKeyboard)

            // Management listing (includeEmptySmartTags) still shows it…
            assertTrue(
                repository
                    .observeAllTagsUnified(includeEmptySmartTags = true)
                    .first()
                    .any { it.name == "GIF" },
            )
            // …the keyboard-surface listing does not; manual tag order otherwise unchanged.
            assertEquals(
                listOf("zeta"),
                repository.observeKeyboardVisibleTagNames().first(),
            )

            repository.setSmartTagHiddenOnKeyboard("GIF", false)
            assertEquals(
                listOf("GIF", "zeta"),
                repository.observeKeyboardVisibleTagNames().first(),
            )
        }

    @Test
    fun observeAllTagsUnifiedPutsSmartFirstThenPersistedManualOrder() =
        runBlocking {
            db.smartTagDao().insert(SmartTagEntity(name = "ZED", predicate = "ANIMATED", params = "{}"))
            db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}"))
            UiTestFixtures.seedImage(db, "a.png", position = 1, tags = listOf("zeta", "alpha"))
            // Animated row so the ANIMATED smart tags have a match and survive the default
            // zero-match filter (observeAllTagsUnified hides smart tags that match nothing).
            UiTestFixtures.seedImage(db, "anim.gif", position = 2, isAnimated = true)
            val tags = repository.observeAllTagsUnified().first()
            // Smart alphabetical (GIF, ZED); manual in the PERSISTED order — insertion here
            // (zeta first), NOT alphabetical (settled tag-manager spec 2026-12-27).
            assertEquals(listOf("GIF", "ZED", "zeta", "alpha"), tags.map { it.name })
            assertEquals(
                listOf(UnifiedTag.Kind.Smart, UnifiedTag.Kind.Smart, UnifiedTag.Kind.Manual, UnifiedTag.Kind.Manual),
                tags.map { it.kind },
            )
        }

    /** Import dedupe: identical bytes are skipped and the EXISTING copy wins — its row
     * (name, tags, order, timestamps) and the stored files are untouched. */
    @Test
    fun importSkipsByteIdenticalImageAndKeepsExistingCopy() =
        runBlocking {
            val first = repository.import(listOf(seedMediaStore()))
            val existingId = first.importedIds.first()
            val existingRow = db.imageDao().getById(existingId)!!
            val imagesDir = File(context.filesDir, "images")
            val before = imagesDir.listFiles()?.toSet() ?: emptySet()

            val second = repository.import(listOf(seedMediaStore("copy.png")))

            assertEquals(0, second.importedIds.size)
            assertEquals(1, second.duplicatesSkipped)
            assertTrue(second.failures.isEmpty())
            assertEquals(existingRow, db.imageDao().getById(existingId))
            assertEquals(before, imagesDir.listFiles()?.toSet() ?: emptySet<File>())
        }

    @Test
    fun importAcceptsDifferentBytesUnderSameName() =
        runBlocking {
            val outcome =
                repository.import(
                    listOf(seedMediaStore("a.png", pngBytes), seedMediaStore("b.png", gifStaticBytes)),
                ) { "same name" }
            assertEquals(2, outcome.importedIds.size)
            val rows = db.imageDao().observeAll().first()
            assertEquals(listOf(1, 2), rows.map { it.image.position })
            assertTrue(rows.all { it.image.name == "same name" })
        }

    @Test
    fun importSkipsSecondOccurrenceWithinSameBatch() =
        runBlocking {
            val outcome = repository.import(listOf(seedMediaStore(), seedMediaStore()))
            assertEquals(1, outcome.importedIds.size)
            assertEquals(1, outcome.duplicatesSkipped)
            assertEquals(
                1,
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .size,
            )
        }

    /** Per-entry failure tolerance: a dead URI is counted and the good URI still imports. */
    @Test
    fun importCountsEntryFailureAndImportsTheRest() =
        runBlocking {
            val imagesDir = File(context.filesDir, "images")
            val before = imagesDir.listFiles()?.toSet() ?: emptySet()
            val dead = Uri.parse("content://app.pjb.reactum.nonexistent/images/2")

            val outcome = repository.import(listOf(seedMediaStore(), dead))

            assertEquals(1, outcome.importedIds.size)
            assertEquals(1, outcome.failures.size)
            assertEquals(
                1,
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .size,
            )
            assertEquals(before.size + 1, imagesDir.listFiles()?.size)
        }

    /** Pre-existing duplicate rows (same hash) are never auto-deleted; dedupe anchors on the
     * lowest-position row and leaves both untouched. */
    @Test
    fun importLeavesPreExistingDuplicateRowsUntouched() =
        runBlocking {
            val first = repository.import(listOf(seedMediaStore()))
            val hash = db.imageDao().getById(first.importedIds.first())!!.contentHash!!
            val dupId =
                db
                    .imageDao()
                    .insert(
                        ImageEntity(
                            name = "dup.png",
                            relPath = "images/dup.png",
                            mimeType = "image/png",
                            widthPx = 2,
                            heightPx = 3,
                            sizeBytes = 1L,
                            position = 2,
                            createdAt = 0L,
                            updatedAt = 0L,
                            contentHash = hash,
                        ),
                    )

            val again = repository.import(listOf(seedMediaStore("again.png")))

            assertEquals(0, again.importedIds.size)
            assertEquals(1, again.duplicatesSkipped)
            assertNotNull(db.imageDao().getById(first.importedIds.first()))
            assertNotNull(db.imageDao().getById(dupId))
        }
}
