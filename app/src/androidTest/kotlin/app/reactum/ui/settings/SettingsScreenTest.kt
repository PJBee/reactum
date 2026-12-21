package app.reactum.ui.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reactum.MainActivity
import app.reactum.UiTestFixtures
import app.reactum.data.prefs.ShareInMode
import app.reactum.data.prefs.SettingsRepository
import app.reactum.data.prefs.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        UiTestFixtures.ensureReady()
        // Settings tests use the APP's real DataStore + Koin graph (persistence is the contract):
        // full app graph so SettingsScreen's Koin lookups resolve (LibraryRepository etc.).
        UiTestFixtures.restoreAppKoin()
        settingsRepository = org.koin.core.context.GlobalContext.get().get<SettingsRepository>()
        rule.activityRule.scenario.recreate()
    }

    @After
    fun tearDown() {
        UiTestFixtures.resetHooks()
        UiTestFixtures.restoreAppKoin()
    }

    @Test
    fun seedDemoRowVisibleInDebugBuilds() {
        UiTestFixtures.openSettings(rule)
        rule.onNodeWithText("Seed demo images").assertExists()
    }

    @Test
    fun themeChangePersistsToDataStore() = runBlocking {
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("theme-dark")).performClick()
        rule.waitForIdle()
        val theme = pollTheme()
        assertEquals(ThemeMode.DARK, theme)
        // ToggleButton (connected group) reports selection via ToggleableState,
        // not the old segmented buttons' Selected key.
        val toggle = rule.onNode(hasTestTag("theme-dark"))
            .fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState]
        assertEquals(androidx.compose.ui.state.ToggleableState.On, toggle)
    }

    @Test
    fun shareModeRoundTrips() {
        UiTestFixtures.openSettings(rule)
        // Clock-pattern row: indicator shows the current selection; tapping the row
        // opens the single-choice dialog.
        // Trailing-slot content is merged by ListItem; the tag lives in the unmerged tree.
        rule.onNodeWithTag("share-indicator", useUnmergedTree = true).assertExists()
        rule.onNode(hasTestTag("share-row")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Edit").assertExists()
        rule.onNode(hasTestTag("share-review")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.REVIEW, pollShare())
        // Selection closes the dialog and moves the indicator.
        rule.onNodeWithText("Edit").assertExists()
        rule.onNode(hasTestTag("share-row")).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("share-quick")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.QUICK, pollShare())
        rule.onNodeWithText("Quick").assertExists()
    }

    @Test
    fun enableKeyboardRowFiresInputMethodSettings() {
        var action: String? = null
        SettingsScreenHooks.intentSink = { action = it.action }
        // The button disables itself when the IME is already enabled; force the
        // not-enabled state so the intent path is deterministic on any device.
        SettingsScreenHooks.imeEnabledOverride = false
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("enable-keyboard")).performClick()
        assertEquals(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS, action)
    }

    @Test
    fun aboutSectionGithubLinkOpensRepo() {
        var data: android.net.Uri? = null
        SettingsScreenHooks.intentSink = { data = it.data }
        UiTestFixtures.openSettings(rule)
        // The version text lives in ListItem's supporting slot, which the list
        // merges for TalkBack; the tag is only visible in the unmerged tree.
        rule.onNodeWithTag("about-version", useUnmergedTree = true).assertExists()
        rule.onNode(hasTestTag("about-github")).performClick()
        assertEquals("https://github.com/PJBee/reactum", data?.toString())
    }

    @Test
    fun enableKeyboardDisabledWhenImeAlreadyEnabled() {
        var action: String? = null
        SettingsScreenHooks.intentSink = { action = it.action }
        SettingsScreenHooks.imeEnabledOverride = true
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("enable-keyboard")).assertIsNotEnabled()
        rule.onNode(hasTestTag("enable-keyboard")).performClick()
        assertEquals(null, action)
    }

    private fun pollTheme(): ThemeMode {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().theme }
            if (value == ThemeMode.DARK) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().theme }
    }

    private fun pollShare(): ShareInMode {
        repeat(50) {
            val value = runBlocking { settingsRepository.settings.first().shareInMode }
            if (value == ShareInMode.REVIEW) return value
            rule.waitForIdle()
            Thread.sleep(100)
        }
        return runBlocking { settingsRepository.settings.first().shareInMode }
    }
}