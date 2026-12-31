package app.pjb.reactum.ui.debug

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression guard for the owner-reported bug (2026-12-31): leaving the debug Test
 * keyboard screen left the Reactum IME on screen. The screen's dispose path must
 * clear focus and run the IME-hide exit seam for every pop path; the seam is observed
 * through [KeyboardTestHooks.imeHideSink] so the test never needs a real IME.
 */
@RunWith(AndroidJUnit4::class)
class KeyboardTestScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun disposingScreenClearsFocusAndRunsImeHideExit() {
        val exited = mutableListOf<android.view.View>()
        KeyboardTestHooks.imeHideSink = { exited.add(it) }
        val visible = mutableStateOf(true)
        try {
            rule.setContent {
                if (visible.value) {
                    KeyboardTestScreen(onBack = {})
                }
            }
            rule.waitForIdle()
            rule.onNode(hasTestTag("keyboard-test-screen")).assertIsDisplayed()
            // Focus the drop target so the exit path has real focus to clear.
            rule.onNode(hasTestTag("keyboard-test-field")).performTouchInput {
                down(center)
                up()
            }
            rule.waitForIdle()
            rule.onNodeWithText("Focused").assertIsDisplayed()
            // Pop the screen the way the toolbar arrow / nav pop disposes it.
            visible.value = false
            rule.waitForIdle()
        } finally {
            KeyboardTestHooks.imeHideSink = null
        }
        assertEquals("exit seam runs once on dispose", 1, exited.size)
        rule.onNode(hasTestTag("keyboard-test-screen")).assertDoesNotExist()
    }

    /** Owner request (2026-12-31): the screen needs a way to open the system input-method
     * picker (switch to Reactum while another IME serves) — a compact stock keyboard icon
     * button beside the settings action; it must be discoverable and route through the
     * [KeyboardTestHooks.imePickerSink] seam in tests. */
    @Test
    fun changeKeyboardButtonTriggersPickerSeam() {
        var picked = 0
        KeyboardTestHooks.imePickerSink = { picked++ }
        try {
            rule.setContent { KeyboardTestScreen(onBack = {}) }
            rule.waitForIdle()
            rule
                .onNode(hasTestTag("keyboard-test-change-keyboard"))
                .assertIsDisplayed()
                .performClick()
            assertEquals("picker seam fires once per tap", 1, picked)
            // The pre-existing settings action stays intact alongside the new button.
            rule.onNode(hasTestTag("keyboard-test-open-settings")).assertIsDisplayed()
        } finally {
            KeyboardTestHooks.imePickerSink = null
        }
    }

    /** Owner refinement (2026-12-31): the settings + picker button row sits right-aligned
     * with the parameter values above it, not hugging the start edge. */
    @Test
    fun actionRowRightAlignsWithStatusValues() {
        rule.setContent { KeyboardTestScreen(onBack = {}) }
        rule.waitForIdle()
        // Status values and the drop target share the 16dp content edge; the button
        // row must end flush with them (owner refinement 2026-12-31).
        val contentEdge =
            rule
                .onNode(hasTestTag("keyboard-test-field"))
                .fetchSemanticsNode()
                .boundsInRoot
                .right
        val picker =
            rule
                .onNode(hasTestTag("keyboard-test-change-keyboard"))
                .fetchSemanticsNode()
                .boundsInRoot
        // Glyph bearings and icon-button insets make the flush edge differ by a couple
        // of pixels; the guard is against the row hugging the start edge instead.
        assertEquals("picker right edge matches content edge", contentEdge, picker.right, 32f)
    }
}
