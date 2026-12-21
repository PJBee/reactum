package app.reactum

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.room.Room
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import app.reactum.data.LibraryRepository
import app.reactum.data.db.ImageEntity
import app.reactum.data.db.ImageTagCrossRef
import app.reactum.data.db.LibraryDatabase
import app.reactum.data.db.TagEntity
import app.reactum.data.prefs.SettingsRepository
import app.reactum.data.seed.DebugSeeder
import app.reactum.di.dbModule
import app.reactum.di.repoModule
import app.reactum.di.vmModule
import app.reactum.ui.library.LibraryScreenHooks
import app.reactum.ui.onboarding.OnboardingScreenHooks
import app.reactum.ui.settings.SettingsScreenHooks
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared fixtures for the UI/Compose suite: process-once initialization ([ensureReady])
 * plus isolated-DB, seeding, and navigation helpers. Classes that genuinely need
 * per-test isolation (OnboardingTest, ShareReceiveTest) keep that setup local.
 */
object UiTestFixtures {

    /** App-under-test context (target process of the instrumentation). */
    val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private val initialized = AtomicBoolean(false)

    /**
     * Process-once initialization: skip onboarding, seed the demo library into the app's
     * real DB (idempotent seeder), and clear production test hooks. Every UI class calls
     * this from its @Before; only the first call in the process does any work.
     * OnboardingTest must leave the flag set for later classes (its @After restores it).
     */
    fun ensureReady() {
        if (!initialized.compareAndSet(false, true)) return
        runBlocking {
            val koin = GlobalContext.get()
            koin.get<SettingsRepository>().setOnboardingDone(true)
            DebugSeeder.seed(context, koin.get<LibraryRepository>())
        }
        resetHooks()
    }

    /** Clears the intent sinks and IME override installed by screen tests. */
    fun resetHooks() {
        LibraryScreenHooks.intentSink = null
        SettingsScreenHooks.intentSink = null
        SettingsScreenHooks.imeEnabledOverride = null
        OnboardingScreenHooks.imeEnabledOverride = null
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
        val db = Room.databaseBuilder(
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
                },
                repoModule,
                vmModule,
            )
        }
        return db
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
    ): Long = runBlocking {
        val id = db.imageDao().insert(
            ImageEntity(
                name = name,
                relPath = "images/$name",
                mimeType = "image/png",
                widthPx = null,
                heightPx = null,
                sizeBytes = 1L,
                position = position,
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )
        tags.forEach { tag ->
            val tagId = db.tagDao().insert(TagEntity(name = tag)).takeIf { it != -1L }
                ?: db.tagDao().getByName(tag)!!.id
            db.imageDao().insertJunction(ImageTagCrossRef(id, tagId))
        }
        id
    }

    /** Seeds an image AND its backing file so file deletion is observable. */
    fun seedImageWithFile(db: LibraryDatabase, name: String, position: Int): Long = runBlocking {
        java.io.File(context.filesDir, "images").mkdirs()
        java.io.File(context.filesDir, "images/$name").writeBytes(byteArrayOf(1, 2, 3))
        db.imageDao().insert(
            ImageEntity(
                name = name,
                relPath = "images/$name",
                mimeType = "image/png",
                widthPx = null,
                heightPx = null,
                sizeBytes = 3L,
                position = position,
                createdAt = 0L,
                updatedAt = 0L,
            ),
        )
    }

    /** Navigates to the settings screen via the gear action. */
    fun openSettings(rule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>) {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasTestTag("settings-screen")).assertExists()
    }
}