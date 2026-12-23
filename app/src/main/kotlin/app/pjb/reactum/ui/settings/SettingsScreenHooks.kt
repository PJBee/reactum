package app.pjb.reactum.ui.settings

import android.content.Intent

/**
 * Test hooks: [intentSink] captures launched intents instead of starting activities;
 * [imeEnabledOverride] forces the IME-enabled state so tests are deterministic
 * (the device's real IME list is environment-dependent).
 */
object SettingsScreenHooks {
    var intentSink: ((Intent) -> Unit)? = null
    var imeEnabledOverride: Boolean? = null
}
