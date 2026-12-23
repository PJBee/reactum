package app.pjb.reactum.keyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface InsertResult {
    data object Committed : InsertResult

    data object CopiedWithPrompt : InsertResult

    data object Rejected : InsertResult
}

/** Clipboard seam (testable): false = field/clipboard rejected the paste. */
interface ClipboardBridge {
    fun setUriClip(uri: Uri): Boolean
}

class AndroidClipboard(
    private val context: Context,
) : ClipboardBridge {
    private val manager = context.getSystemService(ClipboardManager::class.java)!!

    override fun setUriClip(uri: Uri): Boolean =
        runCatching {
            manager.setPrimaryClip(
                ClipData.newUri(context.contentResolver, context.getString(R.string.clip_label_image), uri),
            )
        }.isSuccess
}

/**
 * Insertion (spec §7): commitContent primary path; on false, clipboard + prompt;
 * clipboard rejection → Rejected ("This field doesn't accept images.").
 */
class InsertionController(
    private val clipboard: ClipboardBridge,
) {
    constructor(context: Context) : this(AndroidClipboard(context))

    suspend fun commit(
        ic: InputConnection,
        editorInfo: EditorInfo,
        uri: Uri,
        name: String,
        mime: String,
    ): InsertResult =
        withContext(Dispatchers.Main) {
            val contentInfo =
                InputContentInfoCompat(
                    uri,
                    ClipDescription(name, arrayOf(mime)),
                    null,
                )
            val committed =
                InputConnectionCompat.commitContent(
                    ic,
                    editorInfo,
                    contentInfo,
                    InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                    null,
                )
            if (committed) return@withContext InsertResult.Committed
            if (clipboard.setUriClip(uri)) InsertResult.CopiedWithPrompt else InsertResult.Rejected
        }
}
