package app.pjb.reactum

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.ImageEntity
import app.pjb.reactum.data.db.ImageTagCrossRef
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.TagEntity
import app.pjb.reactum.data.seed.DebugSeeder
import app.pjb.reactum.di.dbModule
import app.pjb.reactum.di.repoModule
import app.pjb.reactum.di.vmModule
import app.pjb.reactum.ui.library.LibraryScreenHooks
import app.pjb.reactum.ui.settings.SettingsScreenHooks
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared fixtures for the instrumentation suite: process-once initialization ([ensureReady])
 * plus isolated-DB, seeding, MediaStore, and navigation helpers. Classes that genuinely
 * need per-test isolation (ShareReceiveTest) keep that setup local.
 */
object UiTestFixtures {
    /** App-under-test context (target process of the instrumentation). */
    val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    /** FileProvider authority for test-generated images. */
    const val TEST_AUTHORITY = "app.pjb.reactum.filesystem"

    /** 1x1 white PNG (Base64) for importer/share-receive tests. */
    const val TEST_PNG_BASE64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="

    /** 2x2 two-frame animated GIF (Base64) for animation-DETECTION tests only (decode/isAnimated);
     * visual fixtures use real assets — see DebugSeeder's seed_images/perry.gif. */
    const val TEST_GIF_ANIMATED_BASE64 =
        "R0lGODlhAgACAPAAAP8AAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQAAAAAACwAAAAAAgACAAACAoRRACH5BAAAAAAALAAAAAACAAIAgACAAAAAAAIChFEAOw=="

    /** 2x2 single-frame GIF (Base64): static GIF must NOT count as animated. */
    const val TEST_GIF_STATIC_BASE64 =
        "R0lGODlhAgACAPAAAP8AAAAAACH5BAAAAAAALAAAAAACAAIAAAIChFEAOw=="

    /** 2x2 static WebP (Base64) for animation-detection tests. */
    const val TEST_WEBP_STATIC_BASE64 =
        "UklGRjgAAABXRUJQVlA4ICwAAACQAQCdASoCAAIAAgA0JaACdLoAA5gA/vmTb/+QH/+QH/+QH/8gP+IXeyAwAA=="

    private val initialized = AtomicBoolean(false)

    /**
     * Process-once initialization: remove the demo library from the app's real DB
     * (idempotent seeder removal) and clear production test hooks. Every UI class calls this
     * from its @Before; only the first call in the process does any work. Tests that need
     * demo rows opt in explicitly (SettingsScreenTest seeds via the seed-demo switch).
     */
    fun ensureReady() {
        if (!initialized.compareAndSet(false, true)) return
        runBlocking {
            val koin = GlobalContext.get()
            DebugSeeder.remove(context, koin.get<LibraryRepository>())
        }
        resetHooks()
    }

    /** Clears the intent sinks and IME overrides installed by screen tests. */
    fun resetHooks() {
        LibraryScreenHooks.intentSink = null
        LibraryScreenHooks.imeEnabledOverride = null
        SettingsScreenHooks.intentSink = null
    }

    /**
     * Per-test isolated FILE database swapped into Koin, returned for seeding/assertions.
     * Unique name per call: in-memory DBs are keyed by class name (data leaks across
     * tests) and closing them races live VM flows (pool-closed crashes). The caller must
     * recreate the activity afterwards (the compose rule launched it against the app Koin)
     * and MUST call [restoreAppKoin] in @After. The DB is intentionally NOT closed — files
     * leak in the test device's data dir, acceptable for instrumentation tests.
     */
    fun useIsolatedDb(allowMainThreadQueries: Boolean = false): LibraryDatabase {
        val db =
            Room
                .databaseBuilder(
                    context,
                    LibraryDatabase::class.java,
                    "uitest-${UUID.randomUUID()}",
                ).apply {
                    if (allowMainThreadQueries) allowMainThreadQueries()
                }.build()
        stopKoin()
        startKoin {
            androidContext(context)
            modules(
                module {
                    single { db }
                    single { db.imageDao() }
                    single { db.tagDao() }
                    single { db.smartTagDao() }
                },
                repoModule,
                vmModule,
            )
        }
        return db
    }

    /**
     * Relaunches the activity after [useIsolatedDb]. A plain `recreate()` is NOT enough:
     * the rule launches the activity before @Before, so the first composition already
     * created ViewModels bound to the app Koin, and ViewModel retention carries them
     * across the relaunch. [androidx.lifecycle.ViewModelStore.clear] drops them so the
     * recreated activity rebinds to the isolated Koin.
     */
    fun recreateForTestKoin(rule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>) {
        rule.activityRule.scenario.onActivity { it.viewModelStore.clear() }
        rule.activityRule.scenario.recreate()
    }

    /** Restores the app's real Koin graph (dbModule + repoModule + vmModule). */
    fun restoreAppKoin() {
        stopKoin()
        startKoin {
            androidContext(context)
            modules(dbModule, repoModule, vmModule)
        }
    }

    /** Inserts an image row (optionally tagged) into [db]; returns its id. */
    fun seedImage(
        db: LibraryDatabase,
        name: String,
        position: Int = 1,
        tags: List<String> = emptyList(),
        widthPx: Int? = null,
        heightPx: Int? = null,
        sizeBytes: Long = 1L,
        isAnimated: Boolean = false,
    ): Long =
        runBlocking {
            val id =
                db.imageDao().insert(
                    ImageEntity(
                        name = name,
                        relPath = "images/$name",
                        mimeType = "image/png",
                        widthPx = widthPx,
                        heightPx = heightPx,
                        sizeBytes = sizeBytes,
                        position = position,
                        createdAt = 0L,
                        updatedAt = 0L,
                        isAnimated = isAnimated,
                    ),
                )
            tags.forEach { tag ->
                // Rank by insertion order (same rule as LibraryRepository.createTag): a
                // default-0 sortOrder would tie and the name tie-break would alphabetize.
                val order = db.tagDao().maxSortOrder() + 1
                val tagId =
                    db.tagDao().insert(TagEntity(name = tag, sortOrder = order)).takeIf { it != -1L }
                        ?: db.tagDao().getByName(tag)!!.id
                db.imageDao().insertJunction(ImageTagCrossRef(id, tagId))
            }
            id
        }

    /** Seeds an image AND its backing file so file deletion is observable. */
    fun seedImageWithFile(
        db: LibraryDatabase,
        name: String,
        position: Int,
    ): Long {
        java.io.File(context.filesDir, "images").mkdirs()
        java.io.File(context.filesDir, "images/$name").writeBytes(byteArrayOf(1, 2, 3))
        return seedImage(db, name, position, sizeBytes = 3L)
    }

    /**
     * Inserts a real image into MediaStore (no permissions needed on API 29+); the caller owns
     * cleanup. Default payload is a 2x3 PNG; pass [bytes] when a test needs content-distinct
     * images (identical bytes are deduped on import by design).
     */
    fun seedMediaStore(
        context: Context,
        name: String,
        bytes: ByteArray? = null,
    ): Uri {
        val payload =
            bytes
                ?: Bitmap
                    .createBitmap(2, 3, Bitmap.Config.ARGB_8888)
                    .let { bmp ->
                        ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
                    }
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val uri =
            context.contentResolver
                .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { it.write(payload) }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        return uri
    }

    /** Navigates to the settings screen via the gear action. */
    fun openSettings(rule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>) {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasTestTag("settings-screen")).assertExists()
    }

    /** Waits for the destructive-confirm dialog (bulk and single delete share the tag). */
    fun awaitDeleteDialog(rule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>) {
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("confirm-delete")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
