package app.pjb.reactum.keyboard

import android.text.InputType
import app.pjb.reactum.keyboardui.FieldState
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldStateTest {
    @Test
    fun passwordInputTypeIsDisabled() {
        assertEquals(
            FieldState.Disabled,
            fieldState(listOf("text/plain"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD),
        )
        assertEquals(
            FieldState.Disabled,
            fieldState(listOf("text/plain"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD),
        )
    }

    @Test
    fun numberInputTypeIsDisabled() {
        assertEquals(
            FieldState.Disabled,
            fieldState(listOf("text/plain"), InputType.TYPE_CLASS_NUMBER),
        )
        assertEquals(
            FieldState.Disabled,
            fieldState(listOf("text/plain"), InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD),
        )
        assertEquals(
            FieldState.Disabled,
            fieldState(listOf("text/plain"), InputType.TYPE_CLASS_PHONE),
        )
    }

    @Test
    fun imageMimeIsAcceptsImages() {
        assertEquals(
            FieldState.AcceptsImages,
            fieldState(listOf("image/*"), InputType.TYPE_CLASS_TEXT),
        )
    }

    @Test
    fun emptyMimesIsClipboardFallback() {
        assertEquals(
            FieldState.ClipboardFallback,
            fieldState(emptyList(), InputType.TYPE_CLASS_TEXT),
        )
        assertEquals(
            FieldState.ClipboardFallback,
            fieldState(listOf("text/plain"), InputType.TYPE_CLASS_TEXT),
        )
    }
}
