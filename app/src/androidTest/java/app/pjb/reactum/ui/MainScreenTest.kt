package app.pjb.reactum.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsSelected
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.ui.screens.MainScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class MainScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tab_row_shows_library_tags_and_settings_tabs() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Library").assertExists()
        composeRule.onNodeWithText("Tags").assertExists()
        composeRule.onNodeWithText("Settings").assertExists()
    }

    @Test
    fun library_tab_is_active_by_default() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Library").assertIsSelected()
    }

    @Test
    fun switching_to_tags_tab_shows_tags_screen() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tags").performClick()
        composeRule.onNodeWithText("No tags yet").assertExists()
    }
}
