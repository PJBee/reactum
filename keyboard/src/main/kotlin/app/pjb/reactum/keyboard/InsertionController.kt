package app.pjb.reactum.keyboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface InsertResult {
    data object Committed : InsertResult

    data object CopiedWithPrompt : InsertResult

    data object Rejected : InsertResult
}

/** Clipboard seam (testable): false = field/clipboard rejected the paste. */
interface ClipboardBridge {
    fun setUriClip(uri: Uri): Boolean

    /** Clears the primary clip only if it still holds [uri] (the clip we set); a later user clip survives. */
    fun clearIfOwned(uri: Uri)
}

class AndroidClipboard(
    private val context: Context,
) : ClipboardBridge {
    private val manager = context.getSystemService(ClipboardManager::class.java)!!

    override fun setUriClip(uri: Uri): Boolean =
        runCatching {
            val clip =
                ClipData.newUri(context.contentResolver, context.getString(R.string.clip_label_image), uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // API 33's EXTRA_IS_SENSITIVE suppresses the system clipboard preview
                // (copy toast / history UI) for this clip — Android 13 behavior change
                // "Hide sensitive content from clipboard". Below 33 the key is ignored,
                // so setting it unconditionally would be harmless but noisy.
                clip.description.extras =
                    PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
            }
            manager.setPrimaryClip(clip)
        }.isSuccess

    override fun clearIfOwned(uri: Uri) {
        runCatching {
            // Only clear while the clip is still ours — a clip the user copied since must
            // survive. Reading the primary clip is allowed for the default IME (Android
            // 10+ clipboard access rules); if the read fails, leave the clip alone.
            if (manager.primaryClip?.getItemAt(0)?.uri == uri) {
                manager.clearPrimaryClip()
            }
        }
    }
}

/**
 * Insertion (spec §7): commitContent primary path; on false, clipboard + prompt;
 * clipboard rejection → Rejected ("This field doesn't accept images.").
 *
 * Clipboard fallback clip lifetime (F-26): the clip holds a content URI to the user's
 * own image and is cleared [CLIP_CLEAR_DELAY_MS] after the last fallback so a forgotten
 * clip does not linger. The timer runs on the caller's scope (the service passes its
 * serviceScope); if the service is destroyed before the delay elapses the pending clear
 * is cancelled and the clip stays — accepted edge case (low risk: a URI to the user's
 * own image behind the signature-guarded provider, the same exposure as before this
 * change). Deliberately NOT cleared on onFinishInputView: the toast tells the user to
 * paste manually, so pasting after closing the keyboard must keep working.
 */
class InsertionController(
    private val clipboard: ClipboardBridge,
    private val scope: CoroutineScope? = null,
) {
    companion object {
        /**
         * Clipboard fallback lifetime (F-26): 60 s — long enough for the user to read
         * the toast, close the keyboard, and long-press → paste; short enough that a
         * forgotten image clip does not persist. Restarts on every new fallback.
         */
        const val CLIP_CLEAR_DELAY_MS = 60_000L
    }

    private var clipClearJob: Job? = null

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
            if (!clipboard.setUriClip(uri)) return@withContext InsertResult.Rejected
            scope?.let { s ->
                clipClearJob?.cancel()
                clipClearJob =
                    s.launch {
                        delay(CLIP_CLEAR_DELAY_MS)
                        clipboard.clearIfOwned(uri)
                    }
            }
            InsertResult.CopiedWithPrompt
        }
}
