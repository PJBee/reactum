package app.reactum.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Test hook: forces the IME-enabled state so tests are deterministic (mirrors SettingsScreenHooks). */
object OnboardingScreenHooks {
    // Snapshot state: tests flip it after first composition and expect recomposition.
    var imeEnabledOverride by mutableStateOf<Boolean?>(null)
}
