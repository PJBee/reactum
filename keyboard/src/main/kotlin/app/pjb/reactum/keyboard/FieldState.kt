package app.pjb.reactum.keyboard

import android.text.InputType
import app.pjb.reactum.core.FieldAcceptance
import app.pjb.reactum.core.mimeAcceptsImages
import app.pjb.reactum.keyboardui.FieldState

/** Keyboard-side field classification factory (spec §7). */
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
