package app.pjb.reactum.keyboard

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout

/**
 * Debug harness for IME smoke (spec §12 exit): one focused EditText per mode.
 *   mode=text     → plain text field (clipboard fallback expected)
 *   mode=password → password field (disabled grid expected)
 * Launched via: adb shell am start -n app.pjb.reactum/app.pjb.reactum.keyboard.TestFieldActivity --es mode text
 * (debug-only; the :keyboard library's debug manifest merges into the single :app debug APK)
 */
class TestFieldActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra("mode") ?: "text"
        val field =
            EditText(this).apply {
                if (mode == "password") {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                hint = "field-$mode"
            }
        setContentView(LinearLayout(this).apply { addView(field) })
        field.requestFocus()
        // Pre-attach requestFocus skips the IME show request; force it after window focus
        // lands (an early request fails at PHASE_CLIENT_VIEW_SERVED).
        field.postDelayed({
            getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                .showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }, 500)
    }
}
