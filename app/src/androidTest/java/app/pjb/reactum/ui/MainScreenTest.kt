package app.pjb.reactum.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsSelected
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.ui.screens.LibraryScreen
import app.pjb.reactum.ui.screens.MainScreen
import app.pjb.reactum.ui.screens.TagsScreen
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
    fun bottom_nav_bar_shows_library_and_tags_tabs() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToSettings = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Library").assertExists()
        composeRule.onNodeWithText("Tag Manager").assertExists()
    }

    @Test
    fun library_tab_is_active_by_default() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToSettings = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Library").assertIsSelected()
    }

    @Test
    fun switching_to_tag_manager_tab_shows_tags_screen() {
        composeRule.setContent {
            MainScreen(
                onNavigateToImport = {},
                onNavigateToSettings = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithText("Tag Manager").performClick()
        composeRule.onNodeWithText("No tags yet").assertExists()
    }

    @Test
    fun overflow_menu_does_not_contain_tag_manager() {
        composeRule.setContent {
            LibraryScreen(
                onNavigateToTags = {},
                onNavigateToSettings = {},
                onNavigateToImport = {},
                onNavigateToImageDetail = {},
            )
        }

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Settings").assertExists()
        composeRule.onNodeWithText("Tag manager").assertDoesNotExist()
    }
}
