package app.pjb.reactum.data.backup

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/** Restore semantics: replace exactness, merge dedupe/append/tag rules, failure safety. */
@RunWith(AndroidJUnit4::class)
class RestoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var storage: ImageStorage
    private lateinit var repository: LibraryRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var archive: BackupArchive
    private lateinit var importer: LibraryBackupImporter
    private val seededUris = mutableListOf<Uri>()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).allowMainThreadQueries().build()
        storage = ImageStorage(context)
        repository = LibraryRepository(context, storage, db.imageDao(), db.tagDao(), db.smartTagDao(), db)
        settingsRepository =
            SettingsRepository(
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                ) {
                    File(tmp.root, "restore.preferences_pb")
                },
            )
        archive = BackupArchive()
        importer = LibraryBackupImporter(context, repository, settingsRepository, archive)
    }

    @After
    fun tearDown() {
        seededUris.forEach { context.contentResolver.delete(it, null, null) }
        db.close()
    }

    private fun seed(
        name: String,
        base64: String,
    ): Uri =
        UiTestFixtures
            .seedMediaStore(context, name, Base64.getDecoder().decode(base64))
            .also { seededUris += it }

    /** Build + validate a backup of the CURRENT library into staging (no SAF involved). */
    private suspend fun stageCurrentLibrary(dirName: String = "restore-test-staging"): StagedBackup {
        val exporter = LibraryExporter(context, repository, settingsRepository, storage, archive)
        val build = exporter.buildManifest(repository.exportSnapshot(), settingsRepository.exportSettings()) { }
        val bytes = ByteArrayOutputStream().also { archive.write(build.manifest, build.imageFiles, it) }.toByteArray()
        return archive.validateAndStage(ByteArrayInputStream(bytes), File(context.cacheDir, dirName))
    }

    private fun wipeSmartTags() {
        db.openHelper.writableDatabase.execSQL("DELETE FROM smart_tags")
    }

    /** REPLACE restores exact metadata, tags, order, smart-tag state, and settings. */
    @Test
    fun replaceRestoresExactMetadataTagsAndSettings() =
        runBlocking {
            repository.import(
                listOf(
                    seed("a.png", UiTestFixtures.TEST_PNG_BASE64),
                    seed("b.png", UiTestFixtures.TEST_GIF_STATIC_BASE64),
                ),
            )
            repository.createTag("fun")
            repository.setTags(
                db
                    .imageDao()
                    .getAllOrdered()
                    .first()
                    .id,
                listOf("fun"),
            )
            // The app seeds the GIF smart tag at startup; test DBs start without it.
            repository.insertSmartTag("GIF", "ANIMATED", "{}")
            db.smartTagDao().setHiddenOnKeyboard("GIF", true)
            settingsRepository.setTheme(ThemeMode.DARK)
            val staged = stageCurrentLibrary()

            // Diverge: add an image, change settings, unhide the smart tag.
            repository.import(listOf(seed("c.png", UiTestFixtures.TEST_WEBP_STATIC_BASE64)))
            settingsRepository.setTheme(ThemeMode.LIGHT)
            db.smartTagDao().setHiddenOnKeyboard("GIF", false)

            val summary = importer.restore(staged, RestoreMode.REPLACE)

            assertEquals(RestoreMode.REPLACE, summary.mode)
            assertEquals(2, summary.imported)
            val images = db.imageDao().getAllOrdered()
            assertEquals(listOf("a.png", "b.png"), images.map { it.name })
            assertEquals(listOf(1, 2), images.map { it.position })
            staged.manifest.images.forEachIndexed { index, entry ->
                assertEquals(entry.createdAt, images[index].createdAt)
                assertEquals(entry.contentHash, images[index].contentHash)
            }
            assertEquals(listOf("fun"), db.tagDao().getAll().map { it.name })
            assertEquals(1, db.imageDao().allJunctions().size)
            assertTrue(db.smartTagDao().getByName("GIF")!!.hiddenOnKeyboard)
            assertEquals(ThemeMode.DARK, settingsRepository.settings.first().theme)
        }

    /** REPLACE applies backup settings and never touches the debug-only seeded flag. */
    @Test
    fun replaceExcludesSeededFlag() =
        runBlocking {
            repository.import(listOf(seed("a.png", UiTestFixtures.TEST_PNG_BASE64)))
            settingsRepository.setSeededImages(true)
            val staged = stageCurrentLibrary("restore-test-seeded")

            importer.restore(staged, RestoreMode.REPLACE)

            assertEquals(true, settingsRepository.settings.first().seededImages)
        }

    /** MERGE dedupes by hash (existing copy wins) and reuses tags case-insensitively. */
    @Test
    fun mergeDedupesAndMergesTagsCaseInsensitively() =
        runBlocking {
            repository.import(
                listOf(
                    seed("a.png", UiTestFixtures.TEST_PNG_BASE64),
                    seed("b.png", UiTestFixtures.TEST_GIF_STATIC_BASE64),
                ),
            )
            val tagId = repository.createTag("fun").let { (it as app.pjb.reactum.data.TagCreateResult.Created).tag.id }
            settingsRepository.setTheme(ThemeMode.DARK)
            val staged = stageCurrentLibrary("restore-test-dedupe")
            // Diverge: rename the tag's case, add a new image; merge must not duplicate either.
            repository.renameTag(tagId, "FUN")
            repository.import(listOf(seed("c.png", UiTestFixtures.TEST_WEBP_STATIC_BASE64)))

            val summary = importer.restore(staged, RestoreMode.MERGE)

            assertEquals(RestoreMode.MERGE, summary.mode)
            assertEquals(0, summary.imported)
            assertEquals(2, summary.duplicatesSkipped)
            assertEquals(listOf("a.png", "b.png", "c.png"), db.imageDao().getAllOrdered().map { it.name })
            assertEquals(listOf(1, 2, 3), db.imageDao().getAllOrdered().map { it.position })
            // Case-insensitive match: existing "FUN" reused, no new row.
            assertEquals(listOf("FUN"), db.tagDao().getAll().map { it.name })
            // Settings preserved in merge mode.
            assertEquals(ThemeMode.DARK, settingsRepository.settings.first().theme)
        }

    /** MERGE appends genuinely new entries contiguously and inserts absent tags after existing. */
    @Test
    fun mergeAppendsNewEntriesContiguously() =
        runBlocking {
            repository.import(listOf(seed("a.png", UiTestFixtures.TEST_PNG_BASE64)))
            repository.createTag("fun")
            repository.setTags(
                db
                    .imageDao()
                    .getAllOrdered()
                    .first()
                    .id,
                listOf("fun"),
            )
            repository.import(listOf(seed("c.png", UiTestFixtures.TEST_WEBP_STATIC_BASE64)))
            repository.setTags(
                db
                    .imageDao()
                    .getAllOrdered()
                    .last()
                    .id,
                listOf("new-tag"),
            )
            val staged = stageCurrentLibrary("restore-test-append")

            // Clean target: wipe everything, then seed one existing image at position 1.
            repository.delete(repository.allImageIds())
            repository.deleteAllTags()
            repository.import(listOf(seed("x.png", UiTestFixtures.TEST_GIF_ANIMATED_BASE64)))

            val summary = importer.restore(staged, RestoreMode.MERGE)

            assertEquals(2, summary.imported)
            assertEquals(0, summary.duplicatesSkipped)
            val images = db.imageDao().getAllOrdered()
            assertEquals(listOf("x.png", "a.png", "c.png"), images.map { it.name })
            assertEquals(listOf(1, 2, 3), images.map { it.position })
            assertEquals(
                listOf("fun", "new-tag"),
                db
                    .tagDao()
                    .getAll()
                    .map { it.name }
                    .sorted(),
            )
            assertEquals(2, db.imageDao().allJunctions().size)
        }

    /** A failed restore (staged file gone) leaves the current library untouched. */
    @Test
    fun failedRestoreLeavesLibraryIntact() =
        runBlocking {
            repository.import(listOf(seed("a.png", UiTestFixtures.TEST_PNG_BASE64)))
            repository.createTag("fun")
            val staged = stageCurrentLibrary("restore-test-failure")
            // Corrupt staging: remove the staged image so the copy phase fails.
            staged.manifest.images.forEach { staged.imageFile(it).delete() }

            val before = db.imageDao().getAllOrdered()
            try {
                importer.restore(staged, RestoreMode.REPLACE)
                throw AssertionError("expected replace to abort")
            } catch (e: BackupRejectedException) {
                throw AssertionError("unexpected rejection: $e")
            } catch (e: Exception) {
                // expected: copy failure aborts before any destructive write
            }
            assertEquals(before, db.imageDao().getAllOrdered())
            assertEquals(listOf("fun"), db.tagDao().getAll().map { it.name })
        }

    /** REPLACE recreates the built-in GIF smart tag when absent. */
    @Test
    fun restoreRecreatesMissingGifSmartTag() =
        runBlocking {
            repository.import(listOf(seed("a.png", UiTestFixtures.TEST_PNG_BASE64)))
            val staged = stageCurrentLibrary("restore-test-gif")
            wipeSmartTags()

            importer.restore(staged, RestoreMode.REPLACE)

            assertNotNull(db.smartTagDao().getByName("GIF"))
        }
}
