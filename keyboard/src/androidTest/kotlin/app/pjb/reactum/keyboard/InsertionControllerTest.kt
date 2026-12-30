package app.pjb.reactum.keyboard

import android.content.ClipboardManager
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputContentInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InsertionControllerTest {
    /** Fake InputConnection: commitContent outcome configurable. */
    private class FakeInputConnection(
        private val contentAccepted: Boolean,
    ) : BaseInputConnection(View(InstrumentationRegistry.getInstrumentation().targetContext), false) {
        var lastContentInfo: InputContentInfo? = null

        override fun commitContent(
            content: InputContentInfo,
            flags: Int,
            opts: Bundle?,
        ): Boolean {
            lastContentInfo = content
            return contentAccepted
        }
    }

    /** Fake clipboard bridge: rejection configurable; records ownership-based clears. */
    private class FakeClipboard(
        private val accepted: Boolean,
    ) : ClipboardBridge {
        var lastUri: Uri? = null
        val cleared = mutableListOf<Uri>()

        override fun setUriClip(uri: Uri): Boolean {
            lastUri = uri
            return accepted
        }

        override fun clearIfOwned(uri: Uri) {
            cleared += uri
        }
    }

    private val editorInfo =
        EditorInfo().apply {
            packageName = "test"
            inputType = InputType.TYPE_CLASS_TEXT
        }

    @Test
    fun commitContentSuccessReturnsCommitted() =
        runBlocking {
            val ic = FakeInputConnection(contentAccepted = true)
            val controller = InsertionController(clipboard = FakeClipboard(accepted = true))
            val result =
                controller.commit(
                    ic = ic,
                    editorInfo = editorInfo,
                    uri = Uri.parse("content://com.reactum.library/images/1/file"),
                    name = "img.png",
                    mime = "image/png",
                )
            assertEquals(InsertResult.Committed, result)
            assertEquals("img.png", ic.lastContentInfo?.description?.label)
        }

    @Test
    fun commitContentFalseFallsBackToClipboardWithPrompt() =
        runBlocking {
            val clipboard = FakeClipboard(accepted = true)
            val controller = InsertionController(clipboard = clipboard)
            val uri = Uri.parse("content://com.reactum.library/images/1/file")
            val result =
                controller.commit(
                    ic = FakeInputConnection(contentAccepted = false),
                    editorInfo = editorInfo,
                    uri = uri,
                    name = "img.png",
                    mime = "image/png",
                )
            assertEquals(InsertResult.CopiedWithPrompt, result)
            assertEquals(uri, clipboard.lastUri)
        }

    @Test
    fun clipboardRejectionReturnsRejected() =
        runBlocking {
            val controller = InsertionController(clipboard = FakeClipboard(accepted = false))
            val result =
                controller.commit(
                    ic = FakeInputConnection(contentAccepted = false),
                    editorInfo = editorInfo,
                    uri = Uri.parse("content://com.reactum.library/images/1/file"),
                    name = "img.png",
                    mime = "image/png",
                )
            assertEquals(InsertResult.Rejected, result)
        }

    // ── F-26: clipboard fallback clip lifetime ─────────────────────────────

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun clipboardFallbackClearsClipAfterTimeout() =
        runBlocking {
            val clipboard = FakeClipboard(accepted = true)
            val scope = TestScope()
            val controller = InsertionController(clipboard = clipboard, scope = scope)
            val uri = Uri.parse("content://com.reactum.library/images/1/file")
            val result =
                controller.commit(
                    ic = FakeInputConnection(contentAccepted = false),
                    editorInfo = editorInfo,
                    uri = uri,
                    name = "img.png",
                    mime = "image/png",
                )
            assertEquals(InsertResult.CopiedWithPrompt, result)
            // Boundary: 59_999 ms in, the clip is still there; +1 ms (plus
            // runCurrent — advanceTimeBy excludes tasks scheduled exactly at
            // the endpoint) clears it.
            scope.advanceTimeBy(InsertionController.CLIP_CLEAR_DELAY_MS - 1)
            assertTrue(clipboard.cleared.isEmpty())
            scope.advanceTimeBy(1)
            scope.runCurrent()
            assertEquals(listOf(uri), clipboard.cleared)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun secondFallbackRestartsClearTimer() =
        runBlocking {
            val clipboard = FakeClipboard(accepted = true)
            val scope = TestScope()
            val controller = InsertionController(clipboard = clipboard, scope = scope)
            val uri1 = Uri.parse("content://com.reactum.library/images/1/file")
            val uri2 = Uri.parse("content://com.reactum.library/images/2/file")
            controller.commit(FakeInputConnection(contentAccepted = false), editorInfo, uri1, "a.png", "image/png")
            scope.advanceTimeBy(40_000)
            // A second fallback replaces the clip and restarts the 60 s timer.
            controller.commit(FakeInputConnection(contentAccepted = false), editorInfo, uri2, "b.png", "image/png")
            scope.advanceTimeBy(40_000)
            // 80 s after the first fallback but only 40 s after the second: no clear yet.
            assertTrue(clipboard.cleared.isEmpty())
            scope.advanceTimeBy(20_000)
            scope.runCurrent() // the clear task sits exactly at the advanced time
            assertEquals(listOf(uri2), clipboard.cleared)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun committedInsertionNeverSchedulesClipClear() =
        runBlocking {
            val clipboard = FakeClipboard(accepted = true)
            val scope = TestScope()
            val controller = InsertionController(clipboard = clipboard, scope = scope)
            controller.commit(
                ic = FakeInputConnection(contentAccepted = true),
                editorInfo = editorInfo,
                uri = Uri.parse("content://com.reactum.library/images/1/file"),
                name = "img.png",
                mime = "image/png",
            )
            scope.advanceTimeBy(InsertionController.CLIP_CLEAR_DELAY_MS * 2)
            assertTrue(clipboard.cleared.isEmpty())
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun nullScopeSchedulesNoClipClear() =
        runBlocking {
            val clipboard = FakeClipboard(accepted = true)
            val scope = TestScope()
            val controller = InsertionController(clipboard = clipboard)
            controller.commit(
                ic = FakeInputConnection(contentAccepted = false),
                editorInfo = editorInfo,
                uri = Uri.parse("content://com.reactum.library/images/1/file"),
                name = "img.png",
                mime = "image/png",
            )
            scope.advanceTimeBy(InsertionController.CLIP_CLEAR_DELAY_MS * 2)
            assertTrue(clipboard.cleared.isEmpty())
        }

    /**
     * F-26 ownership check on the real clipboard: a foreign clip survives, our
     * clip clears. Android 10+ only lets the default IME or the focused window
     * write the clipboard; the plain instrumentation process has neither, so the
     * test skips itself (assumeTrue) where the platform blocks the write — the
     * controller-level timer tests above cover the scheduling logic.
     */
    @Test
    fun clearIfOwnedOnlyClearsOurOwnClip() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val clipboard = AndroidClipboard(context)
        val manager = context.getSystemService(ClipboardManager::class.java)!!
        val mine = Uri.parse("content://com.reactum.library/images/1/file")
        val other = Uri.parse("content://elsewhere/images/2/file")

        assumeTrue("clipboard write blocked in this environment", clipboard.setUriClip(mine))
        assumeTrue(manager.primaryClip != null)
        // The user copied something else in the meantime: our clip must survive.
        clipboard.clearIfOwned(other)
        assertEquals(mine, manager.primaryClip?.getItemAt(0)?.uri)
        // Still ours: clear it.
        clipboard.clearIfOwned(mine)
        assertNull(manager.primaryClip)
    }
}
