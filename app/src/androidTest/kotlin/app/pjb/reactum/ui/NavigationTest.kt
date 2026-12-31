package app.pjb.reactum.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import app.pjb.reactum.MainActivity
import app.pjb.reactum.UiTestFixtures
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() = UiTestFixtures.ensureReady()

    @Test
    fun systemBackFromSettingsReturnsToLibrary() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("settings-screen")).assertExists()
        // System back (gesture/button), not the top-bar arrow: the NavHost pop path
        // that predictive-back transitions drive.
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
    }

    @Test
    fun gearNavigatesToSettingsAndBack() {
        // Library is the start destination: its top bar shows the Settings gear at launch
        // (subsumes the former libraryScreenShowsAtStart — same first assertion, no extra
        // launch).
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("settings-screen")).assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
    }
}
