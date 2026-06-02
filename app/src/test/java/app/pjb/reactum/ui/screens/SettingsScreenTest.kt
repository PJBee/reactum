// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.screens

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.source.api.ThemeMode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class SettingsScreenTest : KoinTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockPrefs: AppPrefs = mockk()

    // Backs prefs.themeMode and is updated by setThemeMode so the toggle's
    // checked state (derived from the flow) reflects clicks, like the real store.
    private val themeModeFlow = MutableStateFlow(ThemeMode.System)

    private val testModule = module {
        single { mockPrefs }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
        every { mockPrefs.themeMode } returns themeModeFlow
        coEvery { mockPrefs.setThemeMode(any()) } answers { themeModeFlow.value = firstArg() }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun setContent() {
        composeRule.setContent {
            SettingsScreen(
                prefs = mockPrefs,
                themeTransitionFlow = MutableSharedFlow(0, extraBufferCapacity = 0),
            )
        }
    }

    @Test
    fun theme_section_shows_all_three_mode_options() {
        setContent()

        composeRule.onNodeWithText("System").assertExists()
        composeRule.onNodeWithText("Light").assertExists()
        composeRule.onNodeWithText("Dark").assertExists()
    }

    @Test
    fun system_theme_is_selected_by_default() {
        themeModeFlow.value = ThemeMode.System
        setContent()

        composeRule.onNodeWithText("System").assertIsOn()
        composeRule.onNodeWithText("Light").assertIsOff()
        composeRule.onNodeWithText("Dark").assertIsOff()
    }

    @Test
    fun clicking_light_theme_selects_it() {
        setContent()

        composeRule.onNodeWithText("Light").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Light").assertIsOn()
        composeRule.onNodeWithText("System").assertIsOff()
        composeRule.onNodeWithText("Dark").assertIsOff()
        assertEquals(ThemeMode.Light, themeModeFlow.value)
    }

    @Test
    fun clicking_dark_theme_selects_it() {
        setContent()

        composeRule.onNodeWithText("Dark").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Dark").assertIsOn()
        composeRule.onNodeWithText("System").assertIsOff()
        composeRule.onNodeWithText("Light").assertIsOff()
        assertEquals(ThemeMode.Dark, themeModeFlow.value)
    }

    @Test
    fun clicking_system_after_another_selection_restores_system() {
        themeModeFlow.value = ThemeMode.Light
        setContent()

        composeRule.onNodeWithText("System").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("System").assertIsOn()
        composeRule.onNodeWithText("Light").assertIsOff()
        assertEquals(ThemeMode.System, themeModeFlow.value)
    }
}
