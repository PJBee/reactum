package app.reactum.ui.onboarding

import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.reactum.MainActivity
import app.reactum.data.prefs.SettingsRepository
import app.reactum.ui.onboarding.OnboardingScreenHooks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val repo: SettingsRepository
        get() =
            org.koin.core.context.GlobalContext
                .get()
                .get()

    // Onboarding IS the subject under test: flag management stays local (not the shared
    // process-once fixture). @After leaves the app ONBOARDED so later UI classes — whose
    // ensureReady() is process-once and won't re-set — still see the library screen.
    @Before
    fun resetFlag() {
        rule.runOnUiThread { OnboardingScreenHooks.imeEnabledOverride = null }
        runBlocking { repo.setOnboardingDone(false) }
    }

    @After
    fun restoreOnboarded() {
        rule.runOnUiThread { OnboardingScreenHooks.imeEnabledOverride = null }
        runBlocking { repo.setOnboardingDone(true) }
    }

    @Test
    fun ctasRenderAndDonePersistsFlag() {
        rule.onNodeWithText("Welcome to Reactum").assertIsDisplayed()
        rule.onNodeWithText("Enable keyboard").assertIsDisplayed()
        rule.onNodeWithText("Import images").assertIsDisplayed()
        rule.onNodeWithText("Get started").performClick()
        rule.waitUntil { runBlocking { repo.settings.first().onboardingDone } }
        rule.onNodeWithText("Get started").assertDoesNotExist()
    }

    /** Guide §7 persistent state: enabled IME → disabled CTA + inline footnote. */
    @Test
    fun enabledImeDisablesCtaAndShowsFootnote() {
        rule.runOnUiThread { OnboardingScreenHooks.imeEnabledOverride = true }
        rule.waitForIdle()
        rule.onNodeWithText("Enable keyboard").assertIsNotEnabled()
        rule.onNodeWithText("Reactum keyboard enabled").assertIsDisplayed()
    }

    @Test
    fun disabledImeKeepsCtaActiveWithFootnote() {
        rule.runOnUiThread { OnboardingScreenHooks.imeEnabledOverride = false }
        rule.waitForIdle()
        rule.onNodeWithText("Enable keyboard").assertIsEnabled()
        rule.onNodeWithText("Reactum keyboard not enabled yet").assertIsDisplayed()
    }

    @Test
    fun keyboardCtaFiresInputMethodSettingsIntent() {
        assertEquals(Settings.ACTION_INPUT_METHOD_SETTINGS, keyboardSettingsIntent().action)
    }

    @Test
    fun importCtaFiresCompanionAppIntent() {
        assertEquals(
            "app.reactum.MainActivity",
            importImagesIntent().component?.className,
        )
    }

    @Test
    fun navGatesOnOnboardingFlag() {
        // Rule launched MainActivity with flag=false (reset in @Before races the initial
        // composition, but the flow re-emits false) → onboarding visible.
        rule.onNodeWithText("Get started").assertIsDisplayed()
        runBlocking { repo.setOnboardingDone(true) }
        rule.onNodeWithText("Get started").assertDoesNotExist()
    }
}
