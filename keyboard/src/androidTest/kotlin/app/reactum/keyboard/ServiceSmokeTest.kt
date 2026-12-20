package app.reactum.keyboard

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lean-path smoke (spec §8): the service binds and onCreateInputView returns a non-null
 * view under 500ms — no provider/DB work in the initial view path.
 */
class ServiceSmokeTest {

    @Test
    fun serviceBindsAndReturnsInputViewUnder500ms() {
        // InputMethodService creates Handlers in onCreate → needs a Looper thread.
        var view: android.view.View? = null
        var elapsedMs = -1L
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val service = ReactumKeyboardService()
            // Service base context is set via the protected ContextWrapper.attachBaseContext
            // (test-only reflection, spec §8 smoke).
            android.content.ContextWrapper::class.java
                .getDeclaredMethod("attachBaseContext", android.content.Context::class.java)
                .apply { isAccessible = true }
                .invoke(service, androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext)
            service.onCreate()
            val startNanos = System.nanoTime()
            view = service.onCreateInputView()
            elapsedMs = (System.nanoTime() - startNanos) / 1_000_000
        }
        assertNotNull("onCreateInputView returned null", view)
        assertTrue("initial view took ${elapsedMs}ms (>= 500ms lean-path budget)", elapsedMs in 0 until 500)
    }
}