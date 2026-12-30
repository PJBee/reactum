package app.pjb.reactum.keyboard

import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputContentInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

    /** Fake clipboard bridge: rejection configurable; records the last URI set. */
    private class FakeClipboard(
        private val accepted: Boolean,
    ) : ClipboardBridge {
        var lastUri: Uri? = null

        override fun setUriClip(uri: Uri): Boolean {
            lastUri = uri
            return accepted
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
}
