package app.pjb.reactum.ui.ime

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

/**
 * Whether Reactum is among the enabled input methods (critique F10). Shared by the library
 * enable-keyboard banner and the settings keyboard row — one live status source.
 */
internal fun Context.isReactumImeEnabled(): Boolean {
    val imm = getSystemService(InputMethodManager::class.java) ?: return false
    // Settings.Secure enabled_input_methods is unreadable at targetSdk 34+;
    // the enabled IME list is the public equivalent. Best-effort: some emulators
    // return stale lists, so a miss keeps the CTA active (safe default).
    return runCatching {
        imm.enabledInputMethodList.any { it.packageName == "app.pjb.reactum.keyboard" }
    }.getOrDefault(false)
}

/** System input-method settings — where the user enables the Reactum IME. */
internal fun keyboardSettingsIntent(): Intent =
    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
