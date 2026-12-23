package app.pjb.reactum.ui.import

import android.content.Context
import android.content.Intent
import android.view.WindowInsetsController
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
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

@RunWith(AndroidJUnit4::class)
class ShareReceiveTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    // Share-receive imports through the app's Koin graph → the app's real DB file.
    private val db: LibraryDatabase by lazy {
        Room.databaseBuilder(context, LibraryDatabase::class.java, "reactum.db").build()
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
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent())
        val name = pollName()
        assertTrue(
            "expected a date-formatted name, got $name",
            name?.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}-\d{2}-\d{2}""")) == true,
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
        ActivityScenario.launch<ShareReceiveActivity>(shareIntent())
        Thread.sleep(500) // let any (incorrect) import land
        val count =
            runBlocking {
                db
                    .imageDao()
                    .observeAll()
                    .first()
                    .size
            }
        assertEquals(0, count)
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
                existingTags = listOf("pets", "memes"),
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
        val darkFlag = pollSystemUiLightFlag(expectLight = false)
        assertTrue("dark theme must clear LIGHT_STATUS_BARS, got $darkFlag", !darkFlag)
        runBlocking { repo.setTheme(ThemeMode.LIGHT) }
        val lightFlag = pollSystemUiLightFlag(expectLight = true)
        assertTrue("light theme must set LIGHT_STATUS_BARS, got $lightFlag", lightFlag)
        runBlocking { repo.setTheme(ThemeMode.SYSTEM) }
        clearLibrary()
    }

    /**
     * Dark UI → light glyphs → APPEARANCE_LIGHT_STATUS_BARS cleared (Theme.kt SideEffect).
     * Read via WindowInsetsController: decorView.systemUiVisibility is a deprecated stub on API 36.
     */
    private fun pollSystemUiLightFlag(expectLight: Boolean): Boolean {
        var seen = !expectLight
        repeat(30) {
            ActivityScenario.launch<ShareReceiveActivity>(shareIntent()).use { scenario ->
                scenario.onActivity { act ->
                    val appearance = act.window.insetsController?.systemBarsAppearance ?: 0
                    val light = appearance and WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS != 0
                    if (light == expectLight) seen = light
                }
            }
            if (seen == expectLight) return seen
            Thread.sleep(100)
        }
        return seen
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
