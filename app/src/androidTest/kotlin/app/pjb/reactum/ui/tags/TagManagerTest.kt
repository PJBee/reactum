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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
        rule.onNode(hasTestTag("tag-chip-pets")).assertNotPresent()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertNotPresent() {
        assertTrue(runCatching { assertExists() }.isFailure)
    }
}
