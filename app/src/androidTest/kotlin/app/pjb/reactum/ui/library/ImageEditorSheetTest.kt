package app.pjb.reactum.ui.library

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.SmartTagEntity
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
import java.io.FileInputStream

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

    /** TODO 9: the info sheet pops in with a spatial spring; once the entrance
     * settles the sheet must be fully on-screen with its actions reachable. */
    @Test
    fun openingInfoSheetSettlesInteractive() {
        UiTestFixtures.seedImage(db, "a.png")
        rule.onAllNodes(hasTestTag("image-cell"))[0].performClick()
        // The entrance spring runs on the test clock; settle it, then the sheet and its
        // actions must be displayed (no stuck/off-screen state from the pop-in).
        rule.mainClock.advanceTimeBy(2_000L)
        rule.onNode(hasTestTag("info-sheet")).assertIsDisplayed()
        rule.onNode(hasTestTag("info-edit")).assertIsDisplayed()
        rule.onNode(hasTestTag("info-delete")).assertIsDisplayed()
    }

    @Test
    fun infoSheetShowsReadOnlyNameAndChips() {
        UiTestFixtures.seedImage(db, "sunset.png", tags = listOf("pets"))
        openInfoSheet()
        rule.onNodeWithText("sunset.png").assertExists()
        rule.onNode(hasTestTag("edit-tag-chip-pets")).assertExists()
        // Edit-mode-only fields are absent until the morph.
        rule.onNode(hasTestTag("edit-name")).assertDoesNotExist()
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

    /** INFO → Edit → Save morphs back to the same sheet's read-only state with the updated
     * name (it must NOT dismiss to the library); a following edit Cancelled reverts to the
     * persisted name. Merged from the former save + cancel pair: identical entry setup, one
     * sequential flow (save first, then the discarded-edit round-trip). */
    @Test
    fun saveAndCancelFromEditReturnToInfoWithUpdatedAndRevertedNames() {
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
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("info-edit")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasTestTag("info-sheet")).assertExists()
        rule.onNode(hasTestTag("edit-name")).assertDoesNotExist()
        rule.onNodeWithText("sunset.png-edited").assertExists()
        assertEquals("sunset.png-edited", pollName(id))
        // Cancel path: a second edit that is discarded must revert to the persisted name.
        morphToEdit()
        rule
            .onNode(hasTestTag("edit-name"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("discarded-name"),
                )
            }
        rule.onNode(hasTestTag("edit-cancel")).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("info-edit")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasTestTag("info-sheet")).assertExists()
        rule.onNode(hasTestTag("edit-name")).assertDoesNotExist()
        rule.onNodeWithText("sunset.png-edited").assertExists()
        rule.onNodeWithText("discarded-name").assertDoesNotExist()
        assertEquals("sunset.png-edited", runBlocking { db.imageDao().getById(id)?.name })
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

    /** Settled spec decision 7: BOTH editor-sheet fields (name + new tag) drive the
     * IME-helper strip when Reactum is the forced default IME. */
    @Test
    fun imeHelperStripTracksBothEditorFields() {
        UiTestFixtures.seedImage(db, "a.png")
        LibraryScreenHooks.imeDefaultOverride = true
        try {
            openInfoSheet()
            morphToEdit()
            rule.onNode(hasTestTag("edit-name")).performClick()
            rule.waitUntil(timeoutMillis = 5_000) {
                rule.onAllNodes(hasTestTag("ime-helper-strip")).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNode(hasTestTag("edit-new-tag")).performClick()
            // Focus moved to the + field: strip follows it (still exactly one instance).
            rule.waitForIdle()
            assertEquals(
                1,
                rule.onAllNodes(hasTestTag("ime-helper-strip")).fetchSemanticsNodes().size,
            )
        } finally {
            LibraryScreenHooks.imeDefaultOverride = null
        }
    }

    /** The editor preview is a fixed 220dp-tall box; it must stay that height after open. */
    @Test
    fun editorPreviewHasFixedHeight() {
        UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        rule.onNodeWithTag("editor-preview").assertHeightIsEqualTo(220.dp)
    }

    /** Regression: the sheet used to weight-expand to the full window height, which
     * oversized the canvas area and made the first ~60dp of a drag-down dead. It must wrap
     * its content under the height cap instead of filling the screen. */
    @Test
    fun infoSheetWrapsContentUnderHeightCap() {
        UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        rule.mainClock.advanceTimeBy(2_000L)
        val screenHeight =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .resources
                .displayMetrics
                .heightPixels
        val sheetHeight =
            rule
                .onNode(hasTestTag("info-sheet"))
                .fetchSemanticsNode()
                .boundsInWindow.height
        assertTrue(
            "sheet must wrap content, not fill the screen: $sheetHeight of $screenHeight",
            sheetHeight < screenHeight * 0.8f,
        )
    }

    /** Regression: a drag-down starting on the preview canvas must move the sheet with the
     * first gesture (no dead zone) and dismiss it past the settle threshold. */
    @Test
    fun dragDownFromPreviewDismissesInfoSheet() {
        UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        rule.mainClock.advanceTimeBy(2_000L)
        val sheetHeight =
            rule
                .onNode(hasTestTag("info-sheet"))
                .fetchSemanticsNode()
                .boundsInWindow.height
        rule.onNodeWithTag("editor-preview").performTouchInput {
            down(center)
            moveTo(center.copy(y = center.y + (sheetHeight * 0.7f).toInt()))
            up()
        }
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("info-sheet")).fetchSemanticsNodes().isEmpty()
        }
    }

    /**
     * Rotating with the edit form open must not reset the sheet to read-only or drop the
     * typed name: sheet form state is [androidx.compose.runtime.saveable.rememberSaveable].
     */
    @Test
    fun editFormSurvivesRecreation() {
        UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        morphToEdit()
        rule.onNode(hasTestTag("edit-name")).performTextReplacement("rotated-name")
        rule.activityRule.scenario.recreate()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("edit-name")).fetchSemanticsNodes().isNotEmpty()
        }
        // Editable fields expose the value via the EditableText semantics entry,
        // not the Text property (which holds the field label).
        val editableText =
            rule
                .onNode(hasTestTag("edit-name"))
                .fetchSemanticsNode()
                .config[SemanticsProperties.EditableText]
        assertEquals("rotated-name", editableText?.text)
    }

    /**
     * In landscape the sheet is height-constrained; the editable fields must stay in the
     * semantics tree (they vanished when the scrollable measured only the 220dp preview).
     */
    @Test
    fun editFieldsSurviveLandscapeRecreation() {
        UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        morphToEdit()
        try {
            setSystemRotation(1)
            rule.activityRule.scenario.recreate()
            rule.waitUntil(timeoutMillis = 5_000) {
                rule.onAllNodes(hasTestTag("edit-name")).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNode(hasTestTag("edit-name")).assertExists()
            rule.onNode(hasTestTag("edit-new-tag")).assertExists()
        } finally {
            setSystemRotation(0)
        }
    }

    /** App process lacks WRITE_SETTINGS; rotate via UiAutomation shell instead. */
    private fun setSystemRotation(rotation: Int) {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val pfd =
            uiAutomation.executeShellCommand(
                "settings put system accelerometer_rotation 0; " +
                    "settings put system user_rotation $rotation",
            )
        FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
        pfd.close()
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

    /** M3 end-aligned action rows: destructive Delete left of the affirmative action; the
     * affirmative button (Edit / Confirm) hugs the sheet's trailing edge in BOTH modes. */
    @Test
    fun actionRowsAreEndAligned() {
        UiTestFixtures.seedImage(db, "a.png")
        openInfoSheet()
        rule.waitForIdle()
        val infoEdit = rule.onNode(hasTestTag("info-edit")).fetchSemanticsNode().boundsInWindow
        val infoDelete = rule.onNode(hasTestTag("info-delete")).fetchSemanticsNode().boundsInWindow
        assertTrue(centerX(infoDelete) < centerX(infoEdit))
        morphToEdit()
        rule.waitForIdle()
        val cancel = rule.onNode(hasTestTag("edit-cancel")).fetchSemanticsNode().boundsInWindow
        val confirm = rule.onNode(hasTestTag("edit-confirm")).fetchSemanticsNode().boundsInWindow
        assertTrue(centerX(cancel) < centerX(confirm))
        // Both modes' affirmative buttons share the same trailing edge (constant sheet padding).
        assertEquals(infoEdit.right, confirm.right, 2f)
    }

    /** Design decision 6: smart-tag names are reserved (criteria-driven membership) —
     * hidden from the editor's tag picker; manual tags still show. */
    @Test
    fun smartTagsHiddenFromPicker() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "clip.gif", 1, tags = listOf("pets"), isAnimated = true)
        openInfoSheet()
        rule.onNode(hasTestTag("edit-tag-chip-pets")).assertExists()
        rule.onNode(hasTestTag("edit-tag-chip-GIF")).assertDoesNotExist()
        morphToEdit()
        rule.onNode(hasTestTag("edit-tag-chip-GIF")).assertDoesNotExist()
    }

    private fun centerX(rect: Rect): Float = (rect.left + rect.right) / 2f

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
