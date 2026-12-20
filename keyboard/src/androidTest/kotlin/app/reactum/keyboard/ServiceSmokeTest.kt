package app.reactum.keyboard

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lean-path smoke (spec §8): the service binds and onCreateInputView returns a non-null
 * view under 500ms — no provider/DB work in the initial view path. Also covers the
 * delayed-eviction wiring: hide schedules release, cache survives immediately after.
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
        android.util.Log.i("ReactumIME", "coldStartMeasured elapsedMs=$elapsedMs")
        assertTrue("initial view took ${elapsedMs}ms (>= 500ms lean-path budget)", elapsedMs in 0 until 500)
    }

    @Test
    fun onStartInputViewReloadsAfterEviction() {
        var cache: GridCache? = null
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val service = ReactumKeyboardService()
            android.content.ContextWrapper::class.java
                .getDeclaredMethod("attachBaseContext", android.content.Context::class.java)
                .apply { isAccessible = true }
                .invoke(service, androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext)
            service.onCreate()
            service.onCreateInputView()
            cache = ReactumKeyboardService::class.java.getDeclaredField("gridCache").apply {
                isAccessible = true
            }.get(service) as GridCache
            // Simulate post-eviction state: a re-show must reload, not show stale/empty.
            GridCache::class.java.getDeclaredField("cached").apply {
                isAccessible = true
            }.set(cache, null)
            service.onStartInputView(android.view.inputmethod.EditorInfo(), false)
        }
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && cache!!.peek() == null) {
            Thread.sleep(50)
        }
        assertTrue("re-show must trigger a grid load after eviction", cache!!.peek() != null)
    }

    @Test
    fun hideSchedulesDelayedEvictionWithoutImmediateClear() {
        var result: GridCache? = null
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val service = ReactumKeyboardService()
            android.content.ContextWrapper::class.java
                .getDeclaredMethod("attachBaseContext", android.content.Context::class.java)
                .apply { isAccessible = true }
                .invoke(service, androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext)
            service.onCreate()
            service.onCreateInputView()
            val cacheField = ReactumKeyboardService::class.java.getDeclaredField("gridCache").apply {
                isAccessible = true
            }
            val cache = cacheField.get(service) as GridCache
            // Warm the cache synchronously so eviction has something to release.
            GridCache::class.java.getDeclaredField("cached").apply {
                isAccessible = true
            }.set(cache, emptyList<app.reactum.core.ImageMeta>())
            service.onFinishInputView(false)
            result = cache
        }
        assertNotNull(result)
        assertTrue("cache must survive immediate post-hide (delayed release)", result!!.peek() != null)
    }
}