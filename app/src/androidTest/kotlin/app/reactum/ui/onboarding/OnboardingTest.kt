package app.reactum.ui.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.reactum.MainActivity
import app.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.provider.Settings

@RunWith(AndroidJUnit4::class)
class OnboardingTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val repo: SettingsRepository
        get() = org.koin.core.context.GlobalContext.get().get()

    // Onboarding IS the subject under test: flag management stays local (not the shared
    // process-once fixture). @After leaves the app ONBOARDED so later UI classes — whose
    // ensureReady() is process-once and won't re-set — still see the library screen.
    @Before
    fun resetFlag() = runBlocking { repo.setOnboardingDone(false) }

    @After
    fun restoreOnboarded() = runBlocking { repo.setOnboardingDone(true) }

    @Test
    fun ctasRenderAndDonePersistsFlag() {
        rule.onNodeWithText("Enable keyboard").assertIsDisplayed()
        rule.onNodeWithText("Import images").assertIsDisplayed()
        rule.onNodeWithText("Get started").performClick()
        rule.waitUntil { runBlocking { repo.settings.first().onboardingDone } }
        rule.onNodeWithText("Get started").assertDoesNotExist()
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