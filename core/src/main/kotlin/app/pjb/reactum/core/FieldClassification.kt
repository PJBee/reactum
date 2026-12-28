// File name is fixed by the remediation plan (M7): it groups the mirrored InputType
// constants with the classification function that consumes them — two top-level
// declarations, so detekt's single-declaration naming rule does not apply by name.
@file:Suppress("MatchingDeclarationName")

package app.pjb.reactum.core

/**
 * Hostile-input classification, extracted to pure JVM (review M7): the bit math
 * over `android.text.InputType` values lives here so it is covered by `:core`
 * JVM tests instead of emulator-bound androidTests.
 *
 * The constants below MIRROR `android.text.InputType` — `:core` must not import
 * `android.*`. They are stable since API 1; drift is guarded by the
 * `mirroredConstantsMatchAndroidTextInputType` androidTest in `:keyboard`.
 */
object InputTypeFlags {
    /** Mirrors [android.text.InputType.TYPE_MASK_CLASS], stable since API 1. */
    const val MASK_CLASS = 0xf

    /** Mirrors [android.text.InputType.TYPE_MASK_VARIATION], stable since API 1. */
    const val MASK_VARIATION = 0xFF0

    /** Mirrors [android.text.InputType.TYPE_CLASS_TEXT], stable since API 1. */
    const val CLASS_TEXT = 1

    /** Mirrors [android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD], stable since API 1. */
    const val VARIATION_PASSWORD = 0x80

    /** Mirrors [android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD], stable since API 1. */
    const val VARIATION_WEB_PASSWORD = 0xE0

    /** Mirrors [android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD], stable since API 1. */
    const val VARIATION_VISIBLE_PASSWORD = 0x90

    /** Mirrors [android.text.InputType.TYPE_CLASS_NUMBER], stable since API 1. */
    const val CLASS_NUMBER = 2

    /** Mirrors [android.text.InputType.TYPE_CLASS_PHONE], stable since API 1. */
    const val CLASS_PHONE = 3
}

/**
 * Hostile = secret or non-commitable input, decided by masking the class
 * ([InputTypeFlags.MASK_CLASS]) and variation ([InputTypeFlags.MASK_VARIATION])
 * bits rather than exact-matching the raw int: Chrome's ImeUtils maps
 * `<input type=password>` to TYPE_CLASS_TEXT|TYPE_TEXT_VARIATION_WEB_PASSWORD,
 * the shown-password state to TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, and ORs
 * TYPE_TEXT_FLAG_* bits (auto-correct, no-suggestions, multi-line) into web
 * inputTypes — any extra bit must not defeat classification (device pass
 * 2026-12-27: github.com/login rendered the grid instead of the disabled state).
 */
fun isHostileInputType(inputType: Int): Boolean {
    val cls = inputType and InputTypeFlags.MASK_CLASS
    val variation = inputType and InputTypeFlags.MASK_VARIATION
    return when (cls) {
        InputTypeFlags.CLASS_TEXT ->
            variation == InputTypeFlags.VARIATION_PASSWORD ||
                variation == InputTypeFlags.VARIATION_WEB_PASSWORD ||
                variation == InputTypeFlags.VARIATION_VISIBLE_PASSWORD
        // Numeric fields (incl. password PINs) and phone fields never take image commits.
        InputTypeFlags.CLASS_NUMBER, InputTypeFlags.CLASS_PHONE -> true
        else -> false
    }
}
