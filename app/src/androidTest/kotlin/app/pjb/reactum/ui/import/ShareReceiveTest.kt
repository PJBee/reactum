package app.pjb.reactum.ui.import

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.MIGRATION_1_2
import app.pjb.reactum.data.db.MIGRATION_2_3
import app.pjb.reactum.data.db.MIGRATION_3_4
import app.pjb.reactum.data.db.TagEntity
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.data.prefs.settingsDataStore
import app.pjb.reactum.ui.library.ImageEditorMode
import app.pjb.reactum.ui.library.ImageEditorSheet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Base64

/** Bound for idling-driven single-launch observation (no relaunch, no sleep polling). */
private const val OBSERVE_TIMEOUT_MS = 3_000L

@RunWith(AndroidJUnit4::class)
class ShareReceiveTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    // Share-receive imports through the app's Koin graph → the app's real DB file.
    private val db: LibraryDatabase by lazy {
        Room
            .databaseBuilder(context, LibraryDatabase::class.java, "reactum.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    }

    @get:org.junit.Rule
    val composeRule = createComposeRule()

    private val pngBytes: ByteArray
        get() = Base64.getDecoder().decode(UiTestFixtures.TEST_PNG_BASE64)

    private fun shareIntent(): Intent =
        Intent(Intent.ACTION_SEND).apply {
            // Explicit component: bare SEND would resolve to the system's default handler.
            setClassName(context.packageName, "app.pjb.reactum.ui.import.ShareReceiveActivity")
            type = "image/png"
            val dir = File(context.cacheDir, "images").apply { mkdirs() }
            val file = File(dir, "shared.png").apply { writeBytes(pngBytes) }
            putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, UiTestFixtures.TEST_AUTHORITY, file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    private fun clearLibrary() =
        runBlocking {
            db
                .imageDao()
                .observeAll()
                .first()
                .forEach { db.imageDao().deleteByIds(listOf(it.image.id)) }
        }

    @After
    fun restoreSettings() {
        // These tests flip shared prefs; restore so later classes in the process
        // (SettingsScreenTest round-trip) don't inherit REVIEW mode.
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.QUICK)
            SettingsRepository(context.settingsDataStore).setTheme(ThemeMode.SYSTEM)
        }
    }

    @Test
    fun sendImageImportsWithDateNameInQuickMode() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.QUICK)
        }
        // Keep the scenario open until the import lands: the activity imports (and finishes
        // itself) inside its lifecycleScope, which is cancelled on destroy.
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent()).use {
            val name = pollName()
            assertTrue(
                "expected a date-formatted name, got $name",
                name?.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}-\d{2}-\d{2}""")) == true,
            )
        }
        clearLibrary()
    }

    /** QUICK dedupe: sharing the same bytes twice lands exactly one copy (existing wins). */
    @Test
    fun quickImportDuplicateSkipsExistingCopy() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.QUICK)
        }
        repeat(2) {
            ActivityScenario.launch<ShareReceiveActivity>(shareIntent()).use { scenario ->
                val deadline = System.currentTimeMillis() + OBSERVE_TIMEOUT_MS
                var state = scenario.state
                while (state != Lifecycle.State.DESTROYED && System.currentTimeMillis() < deadline) {
                    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                    state = scenario.state
                }
                assertEquals(Lifecycle.State.DESTROYED, state)
            }
        }
        val rows = runBlocking { db.imageDao().observeAll().first() }
        assertEquals("duplicate share must not add a second copy", 1, rows.size)
        clearLibrary()
    }

    /**
     * Review fix (finding 1) + malformed-share contract, merged: both bad inputs must
     * reject cleanly in QUICK mode — the activity Toasts and finishes instead of
     * crashing the share flow or sitting on a blank screen, and nothing lands in the
     * library. An uncaught exception in lifecycleScope would kill the app process and
     * fail this test. One sequential flow: dead URI first, then a missing stream.
     */
    @Test
    fun malformedSharesFinishCleanlyWithoutImporting() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.QUICK)
        }
        val deadUriIntent =
            shareIntent().apply {
                // Valid authority, nonexistent path → FileProvider rejects with IllegalArgumentException.
                putExtra(Intent.EXTRA_STREAM, Uri.parse("content://app.pjb.reactum.filesystem/nope.png"))
            }
        ActivityScenario.launch<ShareReceiveActivity>(deadUriIntent).use { scenario ->
            // Poll the scenario STATE (not onActivity: the error path finishes the
            // activity, and onActivity throws once it is destroyed).
            val deadline = System.currentTimeMillis() + OBSERVE_TIMEOUT_MS
            var state = scenario.state
            while (state != Lifecycle.State.DESTROYED && System.currentTimeMillis() < deadline) {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                state = scenario.state
            }
            assertEquals(
                "error path must finish the activity cleanly, state was $state",
                Lifecycle.State.DESTROYED,
                state,
            )
        }
        assertTrue(
            "rejected import must not land in the library",
            runBlocking {
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .isEmpty()
            },
        )
        val missingStreamIntent =
            Intent(Intent.ACTION_SEND).apply {
                setClassName(context.packageName, "app.pjb.reactum.ui.import.ShareReceiveActivity")
                type = "image/png"
                // No EXTRA_STREAM extra.
            }
        ActivityScenario.launch<ShareReceiveActivity>(missingStreamIntent).use { scenario ->
            // Poll the scenario STATE (not onActivity: the activity finishes).
            val deadline = System.currentTimeMillis() + OBSERVE_TIMEOUT_MS
            var state = scenario.state
            while (state != Lifecycle.State.DESTROYED && System.currentTimeMillis() < deadline) {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                state = scenario.state
            }
            assertEquals(
                "malformed share must finish the activity, state was $state",
                Lifecycle.State.DESTROYED,
                state,
            )
        }
        assertTrue(
            "malformed share must not import anything",
            runBlocking {
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .isEmpty()
            },
        )
        clearLibrary()
    }

    /** REVIEW opens the unified sheet in CREATE mode; nothing imports until confirm. */
    @Test
    fun sendImageShowsReviewSheetInReviewMode() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.REVIEW)
        }
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent()).use { scenario ->
            // Deterministic anchor: the review sheet composes asynchronously (settings.first()
            // → setContent). Wait for it to render — a QUICK-mode regression finishes without
            // ever composing, failing here instead of passing on a silent sleep.
            assertTrue("REVIEW mode never rendered the review sheet", waitForReviewSheet(scenario))
            val count =
                runBlocking {
                    db
                        .imageDao()
                        .observeAll()
                        .first()
                        .size
                }
            assertEquals(0, count)
        }
        clearLibrary()
    }

    /** Guide §1: existing library tags are chips; the free-text field adds new ones on confirm. */
    @Test
    fun reviewSheetChipsAndNewTagMergeOnConfirm() {
        var captured: Pair<String, List<String>>? = null
        composeRule.setContent {
            ImageEditorSheet(
                mode = ImageEditorMode.CREATE,
                previewUri = android.net.Uri.parse("file:///shared.png"),
                initialName = "",
                existingTags = listOf("pets", "memes").map { UnifiedTag.Manual(TagEntity(name = it)) },
                initialTags = emptySet(),
                onConfirm = { name, tags -> captured = name to tags },
                onDelete = null,
                onDismiss = {},
            )
        }
        composeRule.onNode(hasTestTag("edit-tag-chip-pets")).performClick()
        composeRule.onNode(hasTestTag("edit-new-tag")).performTextInput("funny")
        composeRule.onNodeWithText("Import").performClick()
        assertEquals(listOf("pets", "funny"), captured?.second)
    }

    /** The review dialog must render under the user's saved theme, not a hardcoded one. */
    @Test
    fun reviewDialogHonorsThemeSetting() {
        val repo = SettingsRepository(context.settingsDataStore)
        runBlocking {
            repo.setShareInMode(ShareInMode.REVIEW)
            repo.setTheme(ThemeMode.DARK)
        }
        val darkFlag = observeSystemUiLightFlag(expectLight = false)
        assertTrue("dark theme must clear LIGHT_STATUS_BARS, got $darkFlag", !darkFlag)
        runBlocking { repo.setTheme(ThemeMode.LIGHT) }
        val lightFlag = observeSystemUiLightFlag(expectLight = true)
        assertTrue("light theme must set LIGHT_STATUS_BARS, got $lightFlag", lightFlag)
        runBlocking { repo.setTheme(ThemeMode.SYSTEM) }
        clearLibrary()
    }

    /**
     * Dark UI → light glyphs → APPEARANCE_LIGHT_STATUS_BARS cleared (Theme.kt SideEffect).
     * Single launch, observed in place: the themed flag lands in a SideEffect after the async
     * setContent, so the read settles as soon as the main-thread queue drains (idling-driven
     * bounded wait — no relaunch storm, no sleep polling).
     * decorView.systemUiVisibility is a deprecated stub on API 36 — read WindowInsetsController.
     */
    private fun observeSystemUiLightFlag(expectLight: Boolean): Boolean {
        var light = false
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent()).use { scenario ->
            val deadline = System.currentTimeMillis() + OBSERVE_TIMEOUT_MS
            do {
                scenario.onActivity { act ->
                    val appearance = act.window.insetsController?.systemBarsAppearance ?: 0
                    light = appearance and WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS != 0
                }
                if (light == expectLight) return light
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            } while (System.currentTimeMillis() < deadline)
        }
        return light
    }

    /** Rotation must not drop the pending REVIEW sheet (activity must not finish / sheet must reappear). */
    @Test
    fun reviewSheetSurvivesRecreation() {
        clearLibrary()
        runBlocking {
            SettingsRepository(context.settingsDataStore).setShareInMode(ShareInMode.REVIEW)
        }
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent()).use { scenario ->
            waitForReviewSheet(scenario)
            scenario.recreate()
            waitForReviewSheet(scenario)
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            // Nothing was imported by recreation alone.
            assertTrue(
                runBlocking {
                    db
                        .imageDao()
                        .observeAll()
                        .first()
                        .isEmpty()
                },
            )
        }
    }

    /** Bounded idling-driven wait for the review sheet's ComposeView to render (REVIEW path). */
    private fun waitForReviewSheet(scenario: ActivityScenario<ShareReceiveActivity>): Boolean {
        val deadline = System.currentTimeMillis() + OBSERVE_TIMEOUT_MS
        do {
            var rendered = false
            scenario.onActivity { act -> rendered = hasComposeView(act.window.decorView) }
            if (rendered) return true
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        } while (System.currentTimeMillis() < deadline)
        return false
    }

    private fun hasComposeView(view: View): Boolean =
        when (view) {
            is ComposeView -> true
            is ViewGroup -> (0 until view.childCount).any { hasComposeView(view.getChildAt(it)) }
            else -> false
        }

    private fun pollName(): String? {
        repeat(50) {
            val rows = runBlocking { db.imageDao().observeAll().first() }
            if (rows.isNotEmpty()) return rows.first().image.name
            Thread.sleep(100)
        }
        return null
    }
}
