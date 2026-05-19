package app.pjb.reactum.ui.screens

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theme_section_shows_all_three_mode_options() {
        composeRule.setContent { SettingsScreen() }

        composeRule.onNodeWithText("System").assertExists()
        composeRule.onNodeWithText("Light").assertExists()
        composeRule.onNodeWithText("Dark").assertExists()
    }

    @Test
    fun system_theme_is_selected_by_default() {
        composeRule.setContent { SettingsScreen() }

        composeRule.onNodeWithText("System").assertIsOn()
        composeRule.onNodeWithText("Light").assertIsOff()
        composeRule.onNodeWithText("Dark").assertIsOff()
    }

    @Test
    fun clicking_light_theme_selects_it() {
        composeRule.setContent { SettingsScreen() }

        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Light").assertIsOn()
        composeRule.onNodeWithText("System").assertIsOff()
        composeRule.onNodeWithText("Dark").assertIsOff()
    }

    @Test
    fun clicking_dark_theme_selects_it() {
        composeRule.setContent { SettingsScreen() }

        composeRule.onNodeWithText("Dark").performClick()

        composeRule.onNodeWithText("Dark").assertIsOn()
        composeRule.onNodeWithText("System").assertIsOff()
        composeRule.onNodeWithText("Light").assertIsOff()
    }

    @Test
    fun clicking_system_after_another_selection_restores_system() {
        composeRule.setContent { SettingsScreen() }

        composeRule.onNodeWithText("Light").performClick()
        composeRule.onNodeWithText("System").performClick()

        composeRule.onNodeWithText("System").assertIsOn()
        composeRule.onNodeWithText("Light").assertIsOff()
    }
}
