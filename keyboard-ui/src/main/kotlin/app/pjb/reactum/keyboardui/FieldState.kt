package app.pjb.reactum.keyboardui

/** Keyboard-side field classification (spec §7): what the focused field can take. */
sealed interface FieldState {
    data object AcceptsImages : FieldState

    data object ClipboardFallback : FieldState

    data object Disabled : FieldState
}
