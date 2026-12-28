package app.pjb.reactum.keyboard

import app.pjb.reactum.core.InputTypeFlags
import app.pjb.reactum.keyboardui.FieldState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Precedence test for the composed [fieldState] factory (review fix, finding 3):
 * a hostile inputType must win even when the MIME list would accept images —
 * piecewise tests in `:core` cover each half, this drives the composition.
 * Pure JVM: [fieldState] only touches pure functions ([InputTypeFlags],
 * `mimeAcceptsImages`) and the [FieldState] sealed interface.
 */
class FieldStateTest {
    /** Hostile (password) + accepting MIME → Disabled: the hostile bit wins. */
    @Test
    fun hostileInputTypeBeatsAcceptingMime() {
        val hostile =
            InputTypeFlags.CLASS_TEXT or InputTypeFlags.VARIATION_WEB_PASSWORD
        assertEquals(FieldState.Disabled, fieldState(listOf("image/*"), hostile))
        // Numeric fields are hostile regardless of MIME.
        assertEquals(FieldState.Disabled, fieldState(listOf("image/png"), InputTypeFlags.CLASS_NUMBER))
    }

    /** Non-hostile (plain text) + accepting MIME → AcceptsImages. */
    @Test
    fun nonHostileInputTypeWithAcceptingMimeAcceptsImages() {
        assertEquals(
            FieldState.AcceptsImages,
            fieldState(listOf("image/png"), InputTypeFlags.CLASS_TEXT),
        )
    }

    /** Non-hostile + rejecting/unknown MIME → ClipboardFallback (baseline parity). */
    @Test
    fun nonHostileInputTypeWithRejectingMimeFallsBackToClipboard() {
        assertEquals(
            FieldState.ClipboardFallback,
            fieldState(listOf("text/plain"), InputTypeFlags.CLASS_TEXT),
        )
        assertEquals(
            FieldState.ClipboardFallback,
            fieldState(emptyList(), InputTypeFlags.CLASS_TEXT),
        )
    }
}
