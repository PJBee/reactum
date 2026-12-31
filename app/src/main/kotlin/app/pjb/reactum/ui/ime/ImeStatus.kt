package app.pjb.reactum.ui.ime

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

/**
 * Whether Reactum is among the enabled input methods (critique F10). Shared by the
 * library enable-keyboard banner and the debug keyboard screen — one live status source.
 */
internal fun Context.isReactumImeEnabled(): Boolean {
    val imm = getSystemService(InputMethodManager::class.java) ?: return false
    // Settings.Secure enabled_input_methods is unreadable at targetSdk 34+;
    // the enabled IME list is the public equivalent. Best-effort: some emulators
    // return stale lists, so a miss keeps the CTA active (safe default).
    return runCatching {
        // Single-APK shape (user decision): the IME service ships inside this same package
        // (:keyboard is a library merged into :app), so the enabled-IME entry's package is
        // app.pjb.reactum, not the old separate app.pjb.reactum.keyboard.
        imm.enabledInputMethodList.any { it.packageName == "app.pjb.reactum" }
    }.getOrDefault(false)
}

/** Reactum's IME id as the platform normalizes it (InputMethodInfo.getId()):
 * `<package>/<service class, relativized when it starts with the package prefix>`.
 * Single-APK shape: package app.pjb.reactum; the merged service FQCN
 * app.pjb.reactum.keyboard.ReactumKeyboardService normalizes to `/.keyboard.ReactumKeyboardService`.
 * Verified on emulator: `adb shell ime list -a -s` + `settings get secure default_input_method`. */
internal const val REACTUM_IME_ID =
    "app.pjb.reactum/.keyboard.ReactumKeyboardService"

/**
 * Whether Reactum is the system default input method, or `null` when undetectable:
 * `Settings.Secure.DEFAULT_INPUT_METHOD` is best-effort only — like
 * `enabled_input_methods`, secure reads are restricted at targetSdk 34+ and may
 * return nothing, so callers must show "unknown" rather than guessing.
 */
internal fun Context.isReactumImeDefault(): Boolean? {
    val currentId =
        runCatching {
            android.provider
                .Settings
                .Secure
                .getString(contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull() ?: return null
    // getId() returns the normalized relative form above; tolerate the fully-qualified
    // manifest class name (app.pjb.reactum.keyboard.ReactumKeyboardService) too.
    return currentId == REACTUM_IME_ID ||
        currentId.endsWith("/.keyboard.ReactumKeyboardService") ||
        currentId == "app.pjb.reactum/app.pjb.reactum.keyboard.ReactumKeyboardService"
}

/** Open the system input-method picker overlay. Works regardless of which IME is
 * currently default — the owner's debug need (switch to Reactum while Gboard serves).
 * `showInputMethodPicker()` is the public platform entry (not the deprecated
 * `setInputMethod`). */
internal fun Context.showInputMethodPicker() {
    getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
}

/** Package of the IME currently connected to a focused field, or `null` when none is.
 * `currentInputMethodInfo` is API 34+, so below that this is undetectable — callers
 * show "none" rather than guessing. */
internal fun Context.currentImePackage(): String? =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        runCatching {
            getSystemService(InputMethodManager::class.java)?.currentInputMethodInfo?.packageName
        }.getOrNull()
    } else {
        null
    }

/** System input-method settings — where the user enables the Reactum IME. */
internal fun keyboardSettingsIntent(): Intent =
    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/**
 * The system input-method PICKER (verified against the platform docs: this is the API that
 * opens the chooser dialog; ACTION_INPUT_METHOD_SETTINGS only opens the settings screen).
 * The IME helper strip's "Pick another" button calls this so the user can switch away
 * without leaving the app.
 */
internal fun Context.openImePicker() {
    getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
}
