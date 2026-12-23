package app.pjb.reactum.keyboard

import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.core.ImageMeta
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lean-path smoke (spec §8): the service binds and onCreateInputView returns a non-null
 * view under 500ms — no provider/DB work in the initial view path. Also covers the
 * delayed-eviction wiring: hide schedules release, cache survives immediately after.
 */
class ServiceSmokeTest {
    /** Attaches a fresh service; InputMethodService creates Handlers in onCreate, so main thread. */
    private fun newAttachedService(): ReactumKeyboardService {
        val service = ReactumKeyboardService()
        // Service base context is set via the protected ContextWrapper.attachBaseContext
        // (test-only reflection, spec §8 smoke).
        ContextWrapper::class.java
            .getDeclaredMethod("attachBaseContext", Context::class.java)
            .apply { isAccessible = true }
            .invoke(service, InstrumentationRegistry.getInstrumentation().targetContext)
        service.onCreate()
        return service
    }

    @Test
    fun serviceBindsAndReturnsInputViewUnder500ms() {
        var view: View? = null
        var elapsedMs = -1L
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val service = newAttachedService()
            val startNanos = System.nanoTime()
            view = service.onCreateInputView()
            elapsedMs = (System.nanoTime() - startNanos) / 1_000_000
        }
        assertNotNull("onCreateInputView returned null", view)
        assertTrue("initial view took ${elapsedMs}ms (>= 500ms lean-path budget)", elapsedMs in 0 until 500)
    }

    @Test
    fun onStartInputViewReloadsAfterEviction() {
        var cache: GridCache? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val service = newAttachedService()
            service.onCreateInputView()
            cache =
                ReactumKeyboardService::class.java
                    .getDeclaredField("gridCache")
                    .apply {
                        isAccessible = true
                    }.get(service) as GridCache
            // Simulate post-eviction state: a re-show must reload, not show stale/empty.
            GridCache::class.java
                .getDeclaredField("cached")
                .apply {
                    isAccessible = true
                }.set(cache, null)
            service.onStartInputView(EditorInfo(), false)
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
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val service = newAttachedService()
            service.onCreateInputView()
            val cacheField =
                ReactumKeyboardService::class.java.getDeclaredField("gridCache").apply {
                    isAccessible = true
                }
            val cache = cacheField.get(service) as GridCache
            // Warm the cache synchronously so eviction has something to release.
            GridCache::class.java
                .getDeclaredField("cached")
                .apply {
                    isAccessible = true
                }.set(cache, emptyList<ImageMeta>())
            service.onFinishInputView(false)
            result = cache
        }
        assertNotNull(result)
        assertTrue("cache must survive immediate post-hide (delayed release)", result!!.peek() != null)
    }
}
