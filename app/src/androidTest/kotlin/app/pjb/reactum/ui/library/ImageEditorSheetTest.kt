package app.pjb.reactum.ui.library

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageEditorSheetTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private lateinit var db: LibraryDatabase

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        // Fresh DB state per test: isolated FILE db (see UiTestFixtures.useIsolatedDb).
        db = UiTestFixtures.useIsolatedDb()
        UiTestFixtures.recreateForTestKoin(rule)
    }

    @After
    fun tearDown() = UiTestFixtures.restoreAppKoin()

    private fun openInfoSheet() {
        rule.onNode(hasTestTag("image-cell")).performClick()
        rule.onNode(hasTestTag("info-sheet")).assertExists()
    }

    private fun morphToEdit() {
        rule.onNode(hasTestTag("info-edit")).performClick()
        rule.onNode(hasTestTag("edit-name")).assertExists()
    }

    @Test
    fun infoSheetShowsReadOnlyNameAndChips() {
        UiTestFixtures.seedImage(db, "sunset.png", tags = listOf("pets"))
        openInfoSheet()
        rule.onNodeWithText("sunset.png").assertExists()
        rule.onNode(hasTestTag("edit-tag-chip-pets")).assertExists()
        // Edit-mode-only fields are absent until the morph.
        assertTrue(runCatching { rule.onNode(hasTestTag("edit-name")).assertExists() }.isFailure)
    }

    @Test
    fun editMorphPersistsRename() {
        val id = UiTestFixtures.seedImage(db, "sunset.png")
        openInfoSheet()
        morphToEdit()
        rule
            .onNode(hasTestTag("edit-name"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("sunset.png-edited"),
                )
            }
        rule.onNode(hasTestTag("edit-confirm")).performClick()
        assertEquals("sunset.png-edited", pollName(id))
    }

    @Test
    fun tagToggleAndNewTagPersist() {
        val id = UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openInfoSheet()
        morphToEdit()
        rule.onNode(hasTestTag("edit-tag-chip-pets")).performClick()
        rule.onNode(hasTestTag("edit-new-tag")).performTextInput("funny")
        rule.onNode(hasTestTag("edit-confirm")).performClick()
        assertEquals(listOf("funny"), pollTags(id, listOf("funny")))
    }

    /** The + button appends fresh selected chips; Save persists every added tag. */
    @Test
    fun addButtonAppendsSelectedChipsAndSavePersistsBoth() {
        val id = UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        morphToEdit()
        listOf("alpha", "beta").forEach { tag ->
            rule.onNode(hasTestTag("edit-new-tag")).performTextInput(tag)
            rule.onNode(hasTestTag("add-tag")).performClick()
        }
        rule.onNode(hasTestTag("edit-tag-chip-alpha")).assertIsSelected()
        rule.onNode(hasTestTag("edit-tag-chip-beta")).assertIsSelected()
        rule.onNode(hasTestTag("edit-confirm")).performClick()
        assertEquals(listOf("alpha", "beta"), pollTags(id, listOf("alpha", "beta")))
    }

    @Test
    fun deleteFromInfoSheetRemovesTheImage() {
        val id = UiTestFixtures.seedImageWithFile(db, "a.png", 1)
        openInfoSheet()
        rule.onNode(hasTestTag("info-delete")).performClick()
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertNull(runBlocking { db.imageDao().getById(id) })
    }

    private fun pollName(id: Long): String? {
        repeat(50) {
            val current = runBlocking { db.imageDao().getById(id)?.name }
            if (current == "sunset.png-edited") return current
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { db.imageDao().getById(id)?.name }
    }

    private fun pollTags(
        id: Long,
        expected: List<String>,
    ): List<String> {
        repeat(50) {
            val current = runBlocking { db.tagDao().tagsForImage(id).first() }
            if (current == expected) return current
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { db.tagDao().tagsForImage(id).first() }
    }
}
