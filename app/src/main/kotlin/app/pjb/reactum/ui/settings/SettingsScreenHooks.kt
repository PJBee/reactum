package app.pjb.reactum.ui.settings

import android.content.Intent
import app.pjb.reactum.BuildConfig

/**
 * Test-only hook read: in release ([BuildConfig.DEBUG] is a compile-time `false`) the read
 * is eliminated and every hook returns null — production never sees test state and R8
 * shrinks [SettingsScreenHooks] as unreferenced.
 */
internal inline fun <T> debugHook(read: () -> T): T? = if (BuildConfig.DEBUG) read() else null

/**
 * Test hooks: [intentSink] captures launched intents instead of starting activities.
 */
internal object SettingsScreenHooks {
    var intentSink: ((Intent) -> Unit)? = null
}
