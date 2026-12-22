package app.reactum.keyboard

import android.text.InputType
import app.reactum.core.FieldAcceptance
import app.reactum.core.mimeAcceptsImages

/** Keyboard-side field classification (spec §7): what the focused field can take. */
sealed interface FieldState {
    data object AcceptsImages : FieldState

    data object ClipboardFallback : FieldState

    data object Disabled : FieldState
}

private val HOSTILE_INPUT_TYPES =
    setOf(
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_CLASS_NUMBER,
        InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
        InputType.TYPE_CLASS_PHONE,
    )

fun fieldState(
    contentMimeTypes: List<String>,
    inputType: Int,
): FieldState =
    when {
        inputType in HOSTILE_INPUT_TYPES -> FieldState.Disabled
        mimeAcceptsImages(contentMimeTypes) == FieldAcceptance.Accepts -> FieldState.AcceptsImages
        else -> FieldState.ClipboardFallback
    }
