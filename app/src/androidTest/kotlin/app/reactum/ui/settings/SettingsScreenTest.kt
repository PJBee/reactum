package app.reactum.ui.settings

import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reactum.MainActivity
import app.reactum.UiTestFixtures
import app.reactum.data.prefs.SettingsRepository
import app.reactum.data.prefs.ShareInMode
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
        // Settings tests use the APP's real DataStore + Koin graph (persistence is the contract).
        UiTestFixtures.restoreAppKoin()
        settingsRepository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()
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
    fun themeChangePersistsToDataStore() {
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("theme-dark")).performClick()
        rule.waitForIdle()
        assertEquals(ThemeMode.DARK, pollTheme())
        // Connected ToggleButton group reports selection via ToggleableState.
        val toggle =
            rule
                .onNode(hasTestTag("theme-dark"))
                .fetchSemanticsNode()
                .config[SemanticsProperties.ToggleableState]
        assertEquals(ToggleableState.On, toggle)
    }

    @Test
    fun shareModeRoundTrips() {
        UiTestFixtures.openSettings(rule)
        // Indicator lives inside the row's semantics subtree — find it unmerged.
        rule.onNode(hasTestTag("share-indicator"), useUnmergedTree = true).assertExists()
        rule.onNode(hasTestTag("share-row")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Edit").assertExists()
        rule.onNode(hasTestTag("share-review")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.REVIEW, pollShare())
        // Select-to-apply-and-close: dialog gone, indicator moved.
        rule.onNode(hasTestTag("share-review")).assertDoesNotExist()
        rule.onNode(hasTestTag("share-indicator"), useUnmergedTree = true).assertExists()
        rule.onNode(hasTestTag("share-row")).performClick()
        rule.waitForIdle()
        rule.onNode(hasTestTag("share-quick")).performClick()
        rule.waitForIdle()
        assertEquals(ShareInMode.QUICK, pollShare())
    }

    @Test
    fun enableKeyboardRowFiresInputMethodSettings() {
        var action: String? = null
        SettingsScreenHooks.intentSink = { action = it.action }
        SettingsScreenHooks.imeEnabledOverride = false
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("enable-keyboard")).performClick()
        assertEquals(Settings.ACTION_INPUT_METHOD_SETTINGS, action)
    }

    @Test
    fun aboutSectionGithubLinkOpensRepo() {
        var data: Uri? = null
        SettingsScreenHooks.intentSink = { data = it.data }
        UiTestFixtures.openSettings(rule)
        rule.onNode(hasTestTag("about-version")).assertExists()
        rule.onNode(hasTestTag("about-github")).performClick()
        assertEquals("https://github.com/PJBee/reactum", data?.toString())
    }

    @Test
    fun keyboardRowShowsEnabledStateWhenImeActive() {
        var action: String? = null
        SettingsScreenHooks.intentSink = { action = it.action }
        SettingsScreenHooks.imeEnabledOverride = true
        UiTestFixtures.openSettings(rule)
        // §7 inline state: supporting text + trailing value; the row navigates to system
        // settings (an app cannot toggle its own IME — no dead disabled pill anymore).
        rule.onNodeWithText("Reactum keyboard enabled").assertExists()
        rule.onNodeWithText("Enabled").assertExists()
        rule.onNode(hasTestTag("enable-keyboard")).performClick()
        assertEquals(Settings.ACTION_INPUT_METHOD_SETTINGS, action)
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
