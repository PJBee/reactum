package app.pjb.reactum.keyboard

import android.text.InputType
import app.pjb.reactum.core.FieldAcceptance
import app.pjb.reactum.core.mimeAcceptsImages
import app.pjb.reactum.keyboardui.FieldState

/**
 * Keyboard-side field classification factory (spec §7).
 *
 * Hostile = secret or non-commitable input, decided by masking the class
 * ([InputType.TYPE_MASK_CLASS]) and variation ([InputType.TYPE_MASK_VARIATION])
 * bits rather than exact-matching the raw int: Chrome's ImeUtils maps
 * `<input type=password>` to TYPE_CLASS_TEXT|TYPE_TEXT_VARIATION_WEB_PASSWORD,
 * the shown-password state to TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, and ORs
 * TYPE_TEXT_FLAG_* bits (auto-correct, no-suggestions, multi-line) into web
 * inputTypes — any extra bit must not defeat classification (device pass
 * 2026-12-27: github.com/login rendered the grid instead of the disabled state).
 */
private fun isHostileInputType(inputType: Int): Boolean {
    val cls = inputType and InputType.TYPE_MASK_CLASS
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return when (cls) {
        InputType.TYPE_CLASS_TEXT ->
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        // Numeric fields (incl. password PINs) and phone fields never take image commits.
        InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE -> true
        else -> false
    }
}

fun fieldState(
    contentMimeTypes: List<String>,
    inputType: Int,
): FieldState =
    when {
        isHostileInputType(inputType) -> FieldState.Disabled
        mimeAcceptsImages(contentMimeTypes) == FieldAcceptance.Accepts -> FieldState.AcceptsImages
        else -> FieldState.ClipboardFallback
    }
