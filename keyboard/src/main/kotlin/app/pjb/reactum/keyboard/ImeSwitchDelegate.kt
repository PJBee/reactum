package app.pjb.reactum.keyboard

/**
 * Platform seam for the "previous keyboard" action button: keeps the tap/long-press
 * behavior unit-testable without a live [android.inputmethodservice.InputMethodService].
 * [ReactumKeyboardService] implements it with the platform calls.
 */
internal interface ImeSwitchDelegate {
    /**
     * Platform `InputMethodService.switchToPreviousInputMethod()`: forces a switch to the
     * last used input method and subtype; returns false when the platform cannot switch
     * (e.g. Reactum is the only enabled IME, so there is no previous one).
     */
    fun switchToPreviousInputMethod(): Boolean

    /** Platform `InputMethodManager.showInputMethodPicker()`: opens the system picker dialog. */
    fun showInputMethodPicker()
}

/**
 * Tap behavior for "previous keyboard": switch to the previously used input method; when the
 * platform cannot switch (returns false) or throws, fall back to opening the system input
 * method picker, so the button never silently no-ops. Long-press always opens the picker
 * (wired directly in the service, no fallback needed).
 */
internal fun switchToPreviousKeyboard(delegate: ImeSwitchDelegate) {
    val switched = runCatching { delegate.switchToPreviousInputMethod() }.getOrDefault(false)
    if (!switched) delegate.showInputMethodPicker()
}
