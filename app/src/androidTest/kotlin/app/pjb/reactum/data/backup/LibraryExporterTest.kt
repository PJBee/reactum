package app.pjb.reactum.data.backup

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.TagCreateResult
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Export pipeline: manifest build, stream write, and re-validation with the Task 3 validator. */
@RunWith(AndroidJUnit4::class)
class LibraryExporterTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LibraryDatabase
    private lateinit var storage: ImageStorage
    private lateinit var repository: LibraryRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var archive: BackupArchive
    private lateinit var exporter: LibraryExporter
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
                    File(tmp.root, "export.preferences_pb")
                },
            )
        archive = BackupArchive()
        exporter = LibraryExporter(context, repository, settingsRepository, storage, archive)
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

    private suspend fun roundTrip(): Pair<BackupManifest, StagedBackup> {
        val snapshot = repository.exportSnapshot()
        val build = exporter.buildManifest(snapshot, settingsRepository.exportSettings()) { }
        val bytes = ByteArrayOutputStream().also { archive.write(build.manifest, build.imageFiles, it) }.toByteArray()
        val staging = File(context.cacheDir, "export-test-staging")
        return build.manifest to archive.validateAndStage(ByteArrayInputStream(bytes), staging)
    }

    /** Seeded library exports to a stream and re-validates: counts and hashes match. */
    @Test
    fun exportWritesManifestAndImageFiles() =
        runBlocking {
            repository.import(
                listOf(
                    seed("a.png", UiTestFixtures.TEST_PNG_BASE64),
                    seed("b.png", UiTestFixtures.TEST_GIF_STATIC_BASE64),
                ),
            )
            repository.createTag("fun")

            val (manifest, staged) = roundTrip()

            assertEquals(2, manifest.images.size)
            assertEquals(2, staged.manifest.images.size)
            manifest.images.forEach { entry ->
                val stored = db.imageDao().getAllOrdered().first { it.name == entry.name }
                assertEquals(stored.contentHash, entry.contentHash)
            }
        }

    /** An unreadable image becomes a counted failure; the rest still export. */
    @Test
    fun exportRecordsUnreadableImageAsFailure() =
        runBlocking {
            repository.import(
                listOf(
                    seed("a.png", UiTestFixtures.TEST_PNG_BASE64),
                    seed("b.png", UiTestFixtures.TEST_GIF_STATIC_BASE64),
                ),
            )
            db
                .imageDao()
                .getAllOrdered()
                .first { it.name == "b.png" }
                .let { storage.file(it.relPath).delete() }

            val snapshot = repository.exportSnapshot()
            val build = exporter.buildManifest(snapshot, settingsRepository.exportSettings()) { }

            assertEquals(1, build.manifest.images.size)
            assertEquals(1, build.failures.size)
            assertTrue(
                build.failures
                    .single()
                    .reason
                    .contains("missing"),
            )
        }

    /** Snapshot carries display order, tag order, smart-tag hidden state, and settings. */
    @Test
    fun exportSnapshotCarriesTagsOrderAndSettings() =
        runBlocking {
            repository.import(
                listOf(
                    seed("a.png", UiTestFixtures.TEST_PNG_BASE64),
                    seed("b.png", UiTestFixtures.TEST_GIF_STATIC_BASE64),
                ),
            )
            val tagId = (repository.createTag("fun") as TagCreateResult.Created).tag.id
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

            val snapshot = repository.exportSnapshot()

            assertEquals(listOf("a.png", "b.png"), snapshot.images.map { it.name })
            assertEquals(listOf("fun"), snapshot.tags.map { it.name })
            assertEquals(1, snapshot.junctions.size)
            assertEquals(tagId, snapshot.junctions.single().tagId)
            assertTrue(snapshot.smartTags.first { it.name == "GIF" }.hiddenOnKeyboard)
        }
}
