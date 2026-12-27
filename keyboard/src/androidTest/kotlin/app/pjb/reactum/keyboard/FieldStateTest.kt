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
    fun visibleWebPasswordIsDisabled() {
        // Chrome's shown-password state (eye toggle / reveal): ImeUtils maps it to
        // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_VISIBLE_PASSWORD — secret either way.
        assertEquals(
            FieldState.Disabled,
            fieldState(
                listOf("text/plain"),
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            ),
        )
    }

    @Test
    fun webPasswordFieldWithFlagBitsIsStillDisabled() {
        // Browsers and native views OR TYPE_TEXT_FLAG_* bits into inputType
        // (Chrome adds AUTO_CORRECT / NO_SUGGESTIONS to web inputs); classification
        // must mask class+variation, not exact-match the raw int.
        val webPassword = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        assertEquals(
            FieldState.Disabled,
            fieldState(
                listOf("text/plain"),
                webPassword or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            ),
        )
    }

    @Test
    fun webTextAndEmailFieldsAreNotDisabled() {
        // Chrome web inputs: <input type=text> → WEB_EDIT_TEXT, type=email →
        // WEB_EMAIL_ADDRESS (plus Chrome's flag bits). Unknown-ish or ordinary web
        // text must NOT be disabled — only secret fields are.
        val webText =
            InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT or
                InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        assertEquals(FieldState.ClipboardFallback, fieldState(emptyList(), webText))
        assertEquals(FieldState.AcceptsImages, fieldState(listOf("image/*"), webText))
        val webEmail = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        assertEquals(FieldState.ClipboardFallback, fieldState(emptyList(), webEmail))
    }

    @Test
    fun unknownInputTypeIsNotDisabled() {
        // inputType 0 (field didn't report one) is not secret semantics — the old
        // exact-match set already passed this, pin it so mask-based checks can't regress.
        assertEquals(FieldState.ClipboardFallback, fieldState(emptyList(), 0))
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
