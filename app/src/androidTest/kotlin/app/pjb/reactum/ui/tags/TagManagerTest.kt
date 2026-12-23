package app.pjb.reactum.ui.tags

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TagManagerTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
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

    private fun openTagManager() {
        rule.onNode(hasTestTag("manage-tags")).performClick()
        rule.onNodeWithText("Tags").assertExists()
        rule.onNode(hasTestTag("tag-row-pets")).assertExists()
    }

    @Test
    fun renameUpdatesAllImagesChipLabels() {
        val id = UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule
            .onNode(hasTestTag("tag-rename-pets"))
            .performSemanticsAction(SemanticsActions.SetText) {
                it(
                    androidx.compose.ui.text
                        .AnnotatedString("animals"),
                )
            }
        rule.onNode(hasTestTag("tag-save-pets")).performClick()
        rule.waitForIdle()
        // junction preserved under the renamed tag
        assertEquals(listOf("animals"), runBlocking { db.tagDao().tagsForImage(id).first() })
        // library chip row shows the new label
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-chip-animals")).assertExists()
    }

    @Test
    fun deleteRemovesTagEverywhere() {
        val id = UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule.onNode(hasTestTag("tag-delete-pets")).performClick()
        rule.onNode(hasTestTag("confirm-delete")).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(runBlocking { db.tagDao().tagsForImage(id).first() }.isEmpty())
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("tag-chip-pets")).assertDoesNotExist()
    }

    /** Design decision 9: the "Smart" section lists criteria-driven tags on the deeper tint
     * with NO manual-tag affordances — membership is criteria-driven, so a rename field or
     * delete button on a smart row would be a lie. Manual rows keep both. */
    @Test
    fun smartSectionHasNoRenameDeleteAffordances() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        rule.onNodeWithText("Smart").assertExists()
        rule.onNode(hasTestTag("tag-section-smart")).assertExists()
        rule.onNode(hasTestTag("smart-tag-row-GIF")).assertExists()
        // Smart rows hide the rename field and the delete button.
        rule.onNode(hasTestTag("tag-rename-GIF")).assertDoesNotExist()
        rule.onNode(hasTestTag("tag-delete-GIF")).assertDoesNotExist()
        // Manual rows keep them (manual section unchanged).
        rule.onNode(hasTestTag("tag-rename-pets")).assertExists()
        rule.onNode(hasTestTag("tag-delete-pets")).assertExists()
    }

    /** Smart rows carry the decorative sparkle (AutoAwesome) identity icon inside the row;
     * manual rows stay icon-free. The row is a plain (non-merging) semantics node, so the
     * icon is its own node under testTag "smart-icon". */
    @Test
    fun smartRowShowsSparkleIconAndManualRowsDoNot() {
        runBlocking { db.smartTagDao().insert(SmartTagEntity(name = "GIF", predicate = "ANIMATED", params = "{}")) }
        UiTestFixtures.seedImage(db, "a.png", tags = listOf("pets"))
        openTagManager()
        val icon = rule.onNode(hasTestTag("smart-icon")).fetchSemanticsNode()
        val smartRow = rule.onNode(hasTestTag("smart-tag-row-GIF")).fetchSemanticsNode().boundsInRoot
        assertTrue("sparkle icon must sit inside the smart row", smartRow.contains(icon.boundsInRoot.center))
        val petsRow = rule.onNode(hasTestTag("tag-row-pets")).fetchSemanticsNode().boundsInRoot
        assertFalse("manual row must not carry the sparkle icon", petsRow.contains(icon.boundsInRoot.center))
    }
}
