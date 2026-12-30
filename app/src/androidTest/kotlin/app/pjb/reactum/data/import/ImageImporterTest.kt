package app.pjb.reactum.data.import

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.ImportFailureKind
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.prefs.ShareInMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class ImageImporterTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var repository: LibraryRepository
    private lateinit var importer: ImageImporter

    private val pngBytes: ByteArray
        get() = Base64.getDecoder().decode(UiTestFixtures.TEST_PNG_BASE64)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).build()
        repository = LibraryRepository(context, ImageStorage(context), db.imageDao(), db.tagDao(), db.smartTagDao(), db)
        importer = ImageImporter(repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun tempImageUri(
        name: String = "photo.png",
        bytes: ByteArray = pngBytes,
    ): android.net.Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, name).apply { writeBytes(bytes) }
        return FileProvider.getUriForFile(context, UiTestFixtures.TEST_AUTHORITY, file)
    }

    @Test
    fun quickImportCopiesBytesAndInsertsWithOriginalFilename() =
        runBlocking {
            val uri = tempImageUri("sunset.png")
            val outcome = importer.importFrom(listOf(uri), ShareInMode.QUICK)

            val image = db.imageDao().getById(outcome.importedIds.first())!!
            assertEquals("sunset.png", image.name)
            val stored = File(context.filesDir, image.relPath)
            assertArrayEquals(pngBytes, stored.readBytes())
        }

    @Test
    fun shareReceiveQuickImportUsesDateBasedName() =
        runBlocking {
            val uri = tempImageUri("IMG_0000.MOV-like.png")
            val dateName = "2026-12-20 03-30-00"
            val outcome = importer.importFrom(listOf(uri), ShareInMode.QUICK, nameOverride = dateName)
            assertEquals(dateName, db.imageDao().getById(outcome.importedIds.first())!!.name)
        }

    @Test
    fun reviewImportAppliesNameOverrideAndTags() =
        runBlocking {
            val uri = tempImageUri()
            val outcome =
                importer.importFrom(
                    listOf(uri),
                    ShareInMode.REVIEW,
                    nameOverride = "my pic",
                    tags = listOf("pets", "funny"),
                )
            val id = outcome.importedIds.first()
            assertEquals("my pic", db.imageDao().getById(id)!!.name)
            assertEquals(
                listOf("funny", "pets"),
                db
                    .tagDao()
                    .tagsForImage(id)
                    .first()
                    .sorted(),
            )
        }

    @Test
    fun importingThreeUrisAppendsSequentialPositions() =
        runBlocking {
            // Content-distinct fixtures: identical bytes are deduped on import by design.
            val uris =
                listOf(
                    tempImageUri("p1.png"),
                    tempImageUri("p2.gif", Base64.getDecoder().decode(UiTestFixtures.TEST_GIF_STATIC_BASE64)),
                    tempImageUri("p3.webp", Base64.getDecoder().decode(UiTestFixtures.TEST_WEBP_STATIC_BASE64)),
                )
            val outcome = importer.importFrom(uris, ShareInMode.QUICK)
            val positions = outcome.importedIds.map { db.imageDao().getById(it)!!.position }
            assertEquals(positions.sorted(), positions)
            assertEquals(3, positions.size)
            assertEquals(positions.first() + 2, positions.last())
        }

    @Test
    fun animatedGifImportMarksIsAnimated() =
        runBlocking {
            val uri = tempImageUri("clip.gif", Base64.getDecoder().decode(UiTestFixtures.TEST_GIF_ANIMATED_BASE64))
            val outcome = importer.importFrom(listOf(uri), ShareInMode.QUICK)
            assertTrue(db.imageDao().getById(outcome.importedIds.first())!!.isAnimated)
        }

    @Test
    fun staticGifImportDoesNotMarkAnimated() =
        runBlocking {
            val uri = tempImageUri("still.gif", Base64.getDecoder().decode(UiTestFixtures.TEST_GIF_STATIC_BASE64))
            val outcome = importer.importFrom(listOf(uri), ShareInMode.QUICK)
            assertFalse(db.imageDao().getById(outcome.importedIds.first())!!.isAnimated)
        }

    @Test
    fun pngImportDoesNotMarkAnimated() =
        runBlocking {
            val outcome = importer.importFrom(listOf(tempImageUri()), ShareInMode.QUICK)
            assertFalse(db.imageDao().getById(outcome.importedIds.first())!!.isAnimated)
        }

    @Test
    fun staticWebpImportDoesNotMarkAnimated() =
        runBlocking {
            val uri = tempImageUri("still.webp", Base64.getDecoder().decode(UiTestFixtures.TEST_WEBP_STATIC_BASE64))
            val outcome = importer.importFrom(listOf(uri), ShareInMode.QUICK)
            assertFalse(db.imageDao().getById(outcome.importedIds.first())!!.isAnimated)
        }

    @Test
    fun fileOverByteCapIsCountedAsFailureAndCleansUp() =
        runBlocking {
            // REAL image fixture (rejection must be the byte cap, not undecodable bytes):
            // the TEST_PNG decodes fine; 16 bytes is below any valid PNG, so the copy aborts.
            val capped = repositoryWith(ImageStorage(context, maxImportBytes = 16)) // 16 B < fixture size
            val imagesDir = File(context.filesDir, "images")
            val before = imagesDir.listFiles()?.toSet() ?: emptySet()

            // Per-entry failure tolerance: the cap rejection is counted, not thrown.
            val outcome = capped.importFrom(listOf(tempImageUri("huge.png")), ShareInMode.QUICK)

            assertTrue(outcome.importedIds.isEmpty())
            assertEquals(1, outcome.failures.size)
            // F-34 wiring: the cap rejection is classified, not just counted.
            assertEquals(ImportFailureKind.Rejected, outcome.failures.single().kind)
            assertTrue(
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .isEmpty(),
            )
            val after = imagesDir.listFiles()?.toSet() ?: emptySet()
            assertEquals(before, after) // partial target file cleaned up
        }

    @Test
    fun imageOverPixelCapIsCountedAsFailureAndCleansUp() =
        runBlocking {
            val capped = repositoryWith(ImageStorage(context, maxDecodePixels = 100)) // 64x64 = 4096 px > cap
            val imagesDir = File(context.filesDir, "images")
            val before = imagesDir.listFiles()?.toSet() ?: emptySet()
            val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            val pngStream = ByteArrayOutputStream()
            // Checked: a false return would silently produce an empty "image" and the
            // rejection would then prove nothing about the pixel cap.
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngStream))
            val png = pngStream.toByteArray()

            // Per-entry failure tolerance: the pixel-cap rejection is counted, not thrown.
            val outcome = capped.importFrom(listOf(tempImageUri("wide.png", png)), ShareInMode.QUICK)

            assertTrue(outcome.importedIds.isEmpty())
            assertEquals(1, outcome.failures.size)
            assertTrue(
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .isEmpty(),
            )
            val after = imagesDir.listFiles()?.toSet() ?: emptySet()
            assertEquals(before, after)
        }

    /** Per-entry failure tolerance: a later URI failure no longer rolls back the batch —
     * the good URI stands, the dead one is counted, and no bytes leak either way. */
    @Test
    fun secondUriFailureIsCountedAndFirstImportStands() =
        runBlocking {
            val good = tempImageUri("first.png")
            val dead = Uri.parse("content://app.pjb.reactum.nonexistent/images/2")
            val outcome = importer.importFrom(listOf(good, dead), ShareInMode.QUICK)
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
        }

    @Test
    fun deadUriIsCountedAsFailureWithoutPartialFiles() =
        runBlocking {
            val imagesDir = File(context.filesDir, "images")
            val before = imagesDir.listFiles()?.toSet() ?: emptySet()
            val dead = Uri.parse("content://app.pjb.reactum.nonexistent/images/1")
            val outcome = importer.importFrom(listOf(dead), ShareInMode.QUICK)
            assertTrue(outcome.importedIds.isEmpty())
            assertEquals(1, outcome.failures.size)
            // F-34 wiring: a dead source URI is a source failure, never a storage message.
            assertEquals(ImportFailureKind.SourceUnavailable, outcome.failures.single().kind)
            assertTrue(
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .isEmpty(),
            )
            val after = imagesDir.listFiles()?.toSet() ?: emptySet()
            assertEquals(before, after) // no partial file left behind
        }

    /** A [LibraryRepository] + [ImageImporter] pair over the test DB with a custom [ImageStorage]. */
    private fun repositoryWith(storage: ImageStorage) =
        ImageImporter(
            LibraryRepository(context, storage, db.imageDao(), db.tagDao(), db.smartTagDao(), db),
        )
}
