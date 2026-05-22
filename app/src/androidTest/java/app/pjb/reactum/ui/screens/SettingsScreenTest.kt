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
import io.mockk.slot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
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
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class SettingsScreenTest : KoinTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mockPrefs: AppPrefs = mockk()

    private val testModule = module {
        single { mockPrefs }
    }

    @Before
    fun setUp() {
        startKoin { modules(testModule) }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun theme_section_shows_all_three_mode_options() {
        composeRule.setContent {
            SettingsScreen(prefs = mockPrefs, themeTransitionFlow = MutableSharedFlow(0, extraBufferCapacity = 0))
        }

        composeRule.onNodeWithText("System").assertExists()
        composeRule.onNodeWithText("Light").assertExists()
        composeRule.onNodeWithText("Dark").assertExists()
    }

    @Test
    fun system_theme_is_selected_by_default() {
        every { mockPrefs.themeMode } returns flowOf(ThemeMode.System)
        composeRule.setContent {
            SettingsScreen(prefs = mockPrefs, themeTransitionFlow = MutableSharedFlow(0, extraBufferCapacity = 0))
        }

        composeRule.onNodeWithText("System").assertIsOn()
        composeRule.onNodeWithText("Light").assertIsOff()
        composeRule.onNodeWithText("Dark").assertIsOff()
    }

    @Test
    fun clicking_light_theme_selects_it() {
        val capturedMode = slot<ThemeMode>()
        var currentMode = ThemeMode.System
        every { mockPrefs.themeMode } returns flowOf(currentMode)
        coEvery { mockPrefs.setThemeMode(capture(capturedMode)) } returns Unit
        composeRule.setContent {
            SettingsScreen(prefs = mockPrefs, themeTransitionFlow = MutableSharedFlow(0, extraBufferCapacity = 0))
        }

        composeRule.onNodeWithText("Light").performClick()

        composeRule.onNodeWithText("Light").assertIsOn()
        composeRule.onNodeWithText("System").assertIsOff()
        composeRule.onNodeWithText("Dark").assertIsOff()
        assertTrue(capturedMode.isCaptured)
        assertEquals(ThemeMode.Light, capturedMode.captured)
    }

    @Test
    fun clicking_dark_theme_selects_it() {
        val capturedMode = slot<ThemeMode>()
        var currentMode = ThemeMode.System
        every { mockPrefs.themeMode } returns flowOf(currentMode)
        coEvery { mockPrefs.setThemeMode(capture(capturedMode)) } returns Unit
        composeRule.setContent {
            SettingsScreen(prefs = mockPrefs, themeTransitionFlow = MutableSharedFlow(0, extraBufferCapacity = 0))
        }

        composeRule.onNodeWithText("Dark").performClick()

        composeRule.onNodeWithText("Dark").assertIsOn()
        composeRule.onNodeWithText("System").assertIsOff()
        composeRule.onNodeWithText("Light").assertIsOff()
        assertTrue(capturedMode.isCaptured)
        assertEquals(ThemeMode.Dark, capturedMode.captured)
    }

    @Test
    fun clicking_system_after_another_selection_restores_system() {
        val capturedMode = slot<ThemeMode>()
        var currentMode = ThemeMode.Light
        every { mockPrefs.themeMode } returns flowOf(currentMode)
        coEvery { mockPrefs.setThemeMode(capture(capturedMode)) } returns Unit
        composeRule.setContent {
            SettingsScreen(prefs = mockPrefs, themeTransitionFlow = MutableSharedFlow(0, extraBufferCapacity = 0))
        }

        composeRule.onNodeWithText("Light").performClick()
        composeRule.onNodeWithText("System").performClick()

        composeRule.onNodeWithText("System").assertIsOn()
        composeRule.onNodeWithText("Light").assertIsOff()
        assertTrue(capturedMode.isCaptured)
        assertEquals(ThemeMode.System, capturedMode.captured)
    }
}
