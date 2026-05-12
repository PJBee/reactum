package app.pjb.reactum.navigation

import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class AppNavHostTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appNavHost_doesNotCrashOnStartup() {
        composeRule.setContent {
            AppNavHost()
        }
        // If we reach here without exception, the test passes.
        // The crash occurs during composition when NavHost builds with
        // a String startDestination but a KClass-registered route exists.
    }
}
