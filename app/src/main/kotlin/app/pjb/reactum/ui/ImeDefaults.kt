package app.pjb.reactum.ui

import android.content.Context
import app.pjb.reactum.ui.ime.isReactumImeDefault
import app.pjb.reactum.ui.library.LibraryScreenHooks
import app.pjb.reactum.ui.library.debugHook

/** Settled spec decision 8 state: "Reactum is the default IME", with the debug-only test
 * hook in front of the real system query (null in release → real value always). Shared by
 * the library screen, editor sheet, and tag manager (all show the IME-helper strip). */
internal fun reactumImeDefault(context: Context): Boolean? =
    debugHook { LibraryScreenHooks.imeDefaultOverride } ?: context.isReactumImeDefault()
