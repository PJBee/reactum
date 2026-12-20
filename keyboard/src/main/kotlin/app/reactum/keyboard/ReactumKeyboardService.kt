package app.reactum.keyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import app.reactum.core.ImageMeta
import coil.Coil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Reactum IME (spec §6/§8): lean initial view, then chips + grid from [GridCache],
 * insertion via [InsertionController], action row. No provider/DB work before first show.
 */
class ReactumKeyboardService : InputMethodService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var gridCache: GridCache
    private lateinit var insertion: InsertionController

    private var editorInfo: EditorInfo? = null
    private var fieldState: FieldState = FieldState.ClipboardFallback
    private var createdAtMs: Long = 0

    override fun onCreateInputView(): View {
        createdAtMs = System.currentTimeMillis()
        android.util.Log.i(TAG, "onCreateInputView ts=$createdAtMs")
        gridCache = GridCache(LibraryClient(this), serviceScope) {
            Coil.imageLoader(this).memoryCache?.clear()
        }
        insertion = InsertionController(this)
        return ComposeView(this).apply {
            // The IME window has no activity lifecycle owner; ComposeView needs one.
            val owner = object : androidx.lifecycle.LifecycleOwner {
                private val registry = androidx.lifecycle.LifecycleRegistry(this)
                override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
            }
            // ViewTreeLifecycleOwner lives in lifecycle-runtime-android; resolve reflectively
            // because the KMP root artifact redirects inconsistently on this toolchain.
            runCatching {
                Class.forName("androidx.lifecycle.ViewTreeLifecycleOwner")
                    .getMethod(
                        "set",
                        android.view.View::class.java,
                        androidx.lifecycle.LifecycleOwner::class.java
                    )
                    .invoke(null, this, owner)
            }
            (owner.lifecycle as? androidx.lifecycle.LifecycleRegistry)?.currentState =
                androidx.lifecycle.Lifecycle.State.RESUMED
            setContent { KeyboardRoot(this@ReactumKeyboardService) }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        // Delayed release: evict grid a few seconds after hide (spec §8).
        if (::gridCache.isInitialized) gridCache.hide()
        super.onFinishInputView(finishingInput)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        android.util.Log.i(TAG, "onStartInputView fieldState=$fieldState")
        super.onStartInputView(info, restarting)
        editorInfo = info
        fieldState = fieldState(info?.contentMimeTypes?.toList().orEmpty(), info?.inputType ?: 0)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    @androidx.compose.runtime.Composable
    private fun KeyboardRoot(service: ReactumKeyboardService) {
        val scope = rememberCoroutineScope()
        var images by remember { mutableStateOf<List<ImageMeta>>(emptyList()) }
        var tags by remember { mutableStateOf<List<String>>(emptyList()) }
        var activeTag by remember { mutableStateOf<String?>(null) }
        var loading by remember { mutableStateOf(true) }

        androidx.compose.runtime.LaunchedEffect(Unit) {
            val metas = service.gridCache.show()
            images = metas
            tags = metas.flatMapTo(mutableSetOf()) { it.tags }.sorted()
            loading = false
            android.util.Log.i(
                "ReactumIME",
                "firstFrame ts=${System.currentTimeMillis()} deltaMs=${System.currentTimeMillis() - service.createdAtMs}"
            )
        }

        KeyboardPanel(
            images = images,
            tags = tags,
            activeTag = activeTag,
            fieldState = fieldState,
            loading = loading,
            onTagSelected = { tag ->
                activeTag = tag
                scope.launch {
                    val metas = if (tag == null) service.gridCache.show()
                    else service.gridCache.show().filter { tag in it.tags }
                    images = metas
                }
            },
            onImageTap = { meta -> insert(service, meta) },
            onBackspace = { currentInputConnection?.deleteSurroundingText(1, 0) },
            onOpenApp = {
                startActivity(
                    Intent().setClassName(packageNameOrApp(), "app.reactum.MainActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            onSwitchIme = { switchToNextInputMethod(false) },
        )
    }

    private fun insert(service: ReactumKeyboardService, meta: ImageMeta) {
        val ic = currentInputConnection ?: return
        val info = editorInfo ?: return
        when (fieldState) {
            FieldState.Disabled -> {
                Log.i(TAG, "insert skipped: field Disabled")
                return
            }
            else -> serviceScope.launch {
                val result = service.insertion.commit(
                    ic = ic,
                    editorInfo = info,
                    uri = LibraryClient.fileUri(meta.refId),
                    name = meta.name,
                    mime = meta.mimeType,
                )
                Log.i(TAG, "insert result=$result name=${meta.name}")
                when (result) {
                    InsertResult.CopiedWithPrompt -> toast(getString(R.string.copied_prompt))
                    InsertResult.Rejected -> toast(getString(R.string.rejected_message))
                    InsertResult.Committed -> Unit
                }
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun packageNameOrApp(): String = "app.reactum"

    companion object {
        private const val TAG = "ReactumIME"
    }
}