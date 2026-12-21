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

    // Panel state lives on the service so every onStartInputView re-triggers a load
    // (post-eviction re-shows must refresh, review finding 1).
    var images by androidx.compose.runtime.mutableStateOf(emptyList<ImageMeta>())
        private set
    var tags by androidx.compose.runtime.mutableStateOf(emptyList<String>())
        private set
    var loading by androidx.compose.runtime.mutableStateOf(true)
        private set

    override fun onCreateInputView(): View {
        createdAtMs = System.currentTimeMillis()
        android.util.Log.i(TAG, "onCreateInputView ts=$createdAtMs")
        // Compose's recomposer walk starts at the IMS panel root; tag the window tree
        // before the input view attaches so the walk finds an owner.
        tagWindowTreeOwners()
        gridCache = GridCache(LibraryClient(this), serviceScope) {
            Coil.imageLoader(this).memoryCache?.clear()
        }
        insertion = InsertionController(this)
        return ComposeView(this).apply {
            setContent { KeyboardRoot(this@ReactumKeyboardService) }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        // Delayed release: evict grid a few seconds after hide (spec §8).
        if (::gridCache.isInitialized) gridCache.hide()
        super.onFinishInputView(finishingInput)
    }

    /**
     * Compose's window-recomposer walk starts at the IMS window root (the parentPanel
     * LinearLayout), above our wrapper — tag every view in the IME window tree that lacks
     * an owner so the walk finds one wherever it starts.
     */
    private fun tagWindowTreeOwners() {
        // savedstate 1.5's SavedStateRegistryOwner extends LifecycleOwner — one owner
        // implements both so a single tag satisfies both Compose walks.
        lateinit var ssController: androidx.savedstate.SavedStateRegistryController
        val owner = object :
            androidx.lifecycle.LifecycleOwner,
            androidx.savedstate.SavedStateRegistryOwner {
            private val registry = androidx.lifecycle.LifecycleRegistry(this)
            override val lifecycle: androidx.lifecycle.Lifecycle get() = registry
            override val savedStateRegistry: androidx.savedstate.SavedStateRegistry
                get() = ssController.savedStateRegistry
        }
        ssController = androidx.savedstate.SavedStateRegistryController.create(owner)
        // performAttach requires the lifecycle to still be INITIALIZED; go RESUMED after.
        ssController.performRestore(null)
        android.util.Log.i(TAG, "restore isRestored=${ssController.savedStateRegistry.isRestored}")
        (owner.lifecycle as? androidx.lifecycle.LifecycleRegistry)?.currentState =
            androidx.lifecycle.Lifecycle.State.RESUMED
        // ViewTree*Owner helpers are runtime-only on this classpath; tag reflectively.
        val lcSet = reflectStatic("ViewTreeLifecycleOwner", "set",
            androidx.lifecycle.LifecycleOwner::class.java) ?: return
        val lcGet = reflectStatic("ViewTreeLifecycleOwner", "get") ?: return
        val ssSet = reflectStatic("savedstate.ViewTreeSavedStateRegistryOwner", "set",
            androidx.savedstate.SavedStateRegistryOwner::class.java) ?: return
        val ssGet = reflectStatic("savedstate.ViewTreeSavedStateRegistryOwner", "get") ?: return
        fun tag(v: android.view.View) {
            if (lcGet.invoke(null, v) == null) lcSet.invoke(null, v, owner)
            if (ssGet.invoke(null, v) == null) ssSet.invoke(null, v, owner)
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) tag(v.getChildAt(i))
            }
        }
        // InputMethodService.getWindow() is the IME Dialog; its Window owns the decor tree.
        window?.window?.decorView?.let(::tag)
    }

    private fun reflectStatic(
        className: String,
        method: String,
        ownerType: Class<*>? = null,
    ): java.lang.reflect.Method? = runCatching {
        val prefix = if (className.startsWith("savedstate.")) "androidx.savedstate." else "androidx.lifecycle."
        Class.forName(prefix + className.removePrefix("savedstate."))
            .getMethod(
                method,
                android.view.View::class.java,
                *(ownerType?.let { arrayOf(it) } ?: emptyArray()),
            )
    }.getOrNull()


    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        android.util.Log.i(TAG, "onStartInputView fieldState=$fieldState")
        tagWindowTreeOwners()
        super.onStartInputView(info, restarting)
        editorInfo = info
        fieldState = fieldState(info?.contentMimeTypes?.toList().orEmpty(), info?.inputType ?: 0)
        serviceScope.launch {
            android.util.Log.i(TAG, "show-load begin")
            val metas = gridCache.show()
            android.util.Log.i(TAG, "show-load end count=${metas.size}")
            images = metas
            tags = metas.flatMapTo(mutableSetOf()) { it.tags }.sorted()
            loading = false
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    @androidx.compose.runtime.Composable
    private fun KeyboardRoot(service: ReactumKeyboardService) {
        val scope = rememberCoroutineScope()
        var activeTag by remember { mutableStateOf<String?>(null) }

        KeyboardPanel(
            images = service.images,
            tags = service.tags,
            activeTag = activeTag,
            fieldState = fieldState,
            loading = service.loading,
            onTagSelected = { tag ->
                activeTag = tag
                scope.launch {
                    val metas = if (tag == null) service.gridCache.show()
                    else service.gridCache.show().filter { tag in it.tags }
                    service.images = metas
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