package app.pjb.reactum.keyboard

import app.pjb.reactum.core.FieldAcceptance
import app.pjb.reactum.core.isHostileInputType
import app.pjb.reactum.core.mimeAcceptsImages
import app.pjb.reactum.keyboardui.FieldState

/**
 * Keyboard-side field classification factory (spec §7). The hostile-input bit
 * math lives in [app.pjb.reactum.core.isHostileInputType] (review M7: pure JVM,
 * covered by `:core` tests).
 */
fun fieldState(
    contentMimeTypes: List<String>,
    inputType: Int,
): FieldState =
    when {
        isHostileInputType(inputType) -> FieldState.Disabled
        mimeAcceptsImages(contentMimeTypes) == FieldAcceptance.Accepts -> FieldState.AcceptsImages
        else -> FieldState.ClipboardFallback
    }
