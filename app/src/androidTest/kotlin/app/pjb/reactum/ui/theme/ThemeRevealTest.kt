package app.pjb.reactum.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import org.junit.Test

/**
 * Black-box checks for the reveal wrapper: content renders, key changes apply,
 * tap-triggered reveals run and settle, and rapid restarts never corrupt state.
 * No pixel assertions; the reveal is verified by the composition settling.
 */
class ThemeRevealTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun childrenRender() {
        rule.setContent {
            ThemeReveal(themeKey = "a") {
                Text("content")
            }
        }
        rule.onNodeWithText("content").assertIsDisplayed()
    }

    @Test
    fun keyChangeWithoutTapUpdatesContentImmediately() {
        val key = mutableStateOf("a")
        rule.setContent {
            ThemeReveal(themeKey = key.value) {
                Text(key.value)
            }
        }
        rule.onNodeWithText("a").assertIsDisplayed()
        rule.runOnIdle { key.value = "b" }
        rule.onNodeWithText("b").assertIsDisplayed()
        rule.onNodeWithText("a").assertDoesNotExist()
    }

    @Test
    fun tapThenKeyChangeRevealsAndSettlesOnNewContent() {
        val key = mutableStateOf("a")
        rule.setContent {
            ThemeReveal(themeKey = key.value) {
                Box {
                    Button(onClick = { key.value = "b" }) {
                        Text("toggle")
                    }
                    Text(key.value)
                }
            }
        }
        rule.onNodeWithText("toggle").performTouchInput { click() }
        // The reveal spring runs; give it room, then the composition must settle
        // on the new theme with no stuck overlay.
        rule.mainClock.advanceTimeBy(2_000L)
        rule.onNodeWithText("b").assertIsDisplayed()
        rule.onNodeWithText("a").assertDoesNotExist()
    }

    @Test
    fun rapidTapsAndKeyChangesSettleWithoutCrash() {
        var clicks by mutableStateOf(0)
        val key = mutableStateOf("a")
        rule.setContent {
            ThemeReveal(themeKey = key.value) {
                Box {
                    Button(
                        onClick = {
                            clicks += 1
                            key.value = "k$clicks"
                        },
                    ) {
                        Text("toggle")
                    }
                    Text(key.value)
                }
            }
        }
        repeat(4) {
            rule.onNodeWithText("toggle").performTouchInput { click() }
            rule.mainClock.advanceTimeBy(60L) // mid-reveal restarts
        }
        rule.mainClock.advanceTimeBy(2_000L)
        rule.onNodeWithText("k4").assertIsDisplayed()
        rule.onNodeWithText("k1").assertDoesNotExist()
    }

    @Test
    fun keyChangesWhileRevealRunsDoNotLeakStaleOverlay() {
        val key = mutableStateOf("a")
        rule.setContent {
            ThemeReveal(themeKey = key.value) {
                Text(key.value)
            }
        }
        rule.onNodeWithText("a").assertIsDisplayed()
        // No tap: ambient-style change mid composition, then another; both instant.
        rule.runOnIdle { key.value = "b" }
        rule.mainClock.advanceTimeBy(16L)
        rule.runOnIdle { key.value = "c" }
        rule.mainClock.advanceTimeBy(2_000L)
        rule.onNodeWithText("c").assertIsDisplayed()
        rule.onNodeWithText("b").assertDoesNotExist()
    }
}
