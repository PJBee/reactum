package app.pjb.reactum.keyboard

import android.text.InputType
import app.pjb.reactum.core.InputTypeFlags
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Drift guard for the pure-JVM mirror in `:core` `InputTypeFlags`: `:core` must
 * not import `android.*`, so the constants are duplicated here — this test fails
 * if the platform values ever move. The behavioral classification cases moved to
 * JVM (`core/src/test/.../FieldClassificationTest.kt`, review M7).
 */
class FieldStateTest {
    @Test
    fun mirroredConstantsMatchAndroidTextInputType() {
        assertEquals(InputType.TYPE_MASK_CLASS, InputTypeFlags.MASK_CLASS)
        assertEquals(InputType.TYPE_MASK_VARIATION, InputTypeFlags.MASK_VARIATION)
        assertEquals(InputType.TYPE_CLASS_TEXT, InputTypeFlags.CLASS_TEXT)
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputTypeFlags.VARIATION_PASSWORD)
        assertEquals(InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputTypeFlags.VARIATION_WEB_PASSWORD)
        assertEquals(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputTypeFlags.VARIATION_VISIBLE_PASSWORD)
        assertEquals(InputType.TYPE_CLASS_NUMBER, InputTypeFlags.CLASS_NUMBER)
        assertEquals(InputType.TYPE_CLASS_PHONE, InputTypeFlags.CLASS_PHONE)
    }
}
