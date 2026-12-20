package app.reactum.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reactum.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    @org.junit.Before
    fun skipOnboarding() = app.reactum.ui.SkipOnboarding.apply()


    @Test
    fun libraryScreenShowsAtStart() {
        rule.onNode(hasTestTag("search-field")).assertIsDisplayed()
    }

    @Test
    fun gearNavigatesToSettingsAndBack() {
        rule.onNode(hasTestTag("search-field")).assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("settings-screen")).assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNode(hasTestTag("search-field")).assertIsDisplayed()
    }
}