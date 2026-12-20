package app.reactum.ui.library

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import app.reactum.MainActivity
import app.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class LibraryRecreateTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun skipOnboarding() = runBlocking {
        org.koin.core.context.GlobalContext.get()
            .get<SettingsRepository>().setOnboardingDone(true)
    }

    @Test
    fun searchStateSurvivesRecreation() {
        // Wait for the onboarding→library switch triggered by @Before before typing.
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasTestTag("search-field")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasTestTag("search-field")).performTextInput("seed")
        rule.activityRule.scenario.recreate()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodes(hasText("seed")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}