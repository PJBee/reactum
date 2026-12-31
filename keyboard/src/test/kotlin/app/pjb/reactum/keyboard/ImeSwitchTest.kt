package app.pjb.reactum.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

/** "Previous keyboard" tap behavior: switch, with the picker as fallback (TODO item 5). */
class ImeSwitchTest {
    private class FakeDelegate(
        private val canSwitch: Boolean = true,
        private val throws: Boolean = false,
    ) : ImeSwitchDelegate {
        var previousSwitchCalls = 0
            private set
        var pickerShown = 0
            private set

        override fun switchToPreviousInputMethod(): Boolean {
            previousSwitchCalls++
            if (throws) throw IllegalStateException("platform refused")
            return canSwitch
        }

        override fun showInputMethodPicker() {
            pickerShown++
        }
    }

    @Test
    fun switchSucceedsDoesNotOpenPicker() {
        val delegate = FakeDelegate(canSwitch = true)
        switchToPreviousKeyboard(delegate)
        assertEquals(1, delegate.previousSwitchCalls)
        assertEquals(0, delegate.pickerShown)
    }

    @Test
    fun switchRefusedFallsBackToPicker() {
        val delegate = FakeDelegate(canSwitch = false)
        switchToPreviousKeyboard(delegate)
        assertEquals(1, delegate.previousSwitchCalls)
        assertEquals(1, delegate.pickerShown)
    }

    @Test
    fun switchThrowingFallsBackToPicker() {
        val delegate = FakeDelegate(throws = true)
        switchToPreviousKeyboard(delegate)
        assertEquals(1, delegate.pickerShown)
    }
}
