package app.reactum.ui.library

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.reactum.MainActivity
import app.reactum.UiTestFixtures
import app.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class LibraryRecreateTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() = UiTestFixtures.ensureReady()

    @Test
    fun searchStateSurvivesRecreation() {
        // Wait for the onboarding→library switch triggered by @Before before typing.
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("search-field")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasTestTag("search-field")).performTextInput("seed")
        rule.activityRule.scenario.recreate()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasText("seed")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @After
    fun tearDown() {
        // This test flips shared preview state; restore it so later classes in the
        // process don't inherit an open preview panel (duplicate chip nodes).
        runBlocking { GlobalContext.get().get<SettingsRepository>().setPreviewExpanded(false) }
    }

    /** Review-focus 3: preview expansion persists through SettingsRepository across recreation. */
    @Test
    fun previewExpandedSurvivesRecreation() {
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("handle-bar-expand")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasTestTag("handle-bar-expand")).performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("preview-panel")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.activityRule.scenario.recreate()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("preview-panel")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}