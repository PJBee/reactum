package app.pjb.reactum.ui.settings

import android.content.Intent

/**
 * Test hooks: [intentSink] captures launched intents instead of starting activities.
 */
object SettingsScreenHooks {
    var intentSink: ((Intent) -> Unit)? = null
}
