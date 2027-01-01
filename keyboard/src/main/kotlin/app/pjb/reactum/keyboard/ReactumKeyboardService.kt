package app.pjb.reactum.keyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.keyboardui.FieldState
import app.pjb.reactum.keyboardui.ReactumImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.lang.reflect.Method

/** Package of the companion app, opened from the IME action row. */
private const val PACKAGE_NAME = "app.pjb.reactum"

/**
 * Reactum IME (spec §6/§8): lean initial view, then chips + grid from [GridCache],
 * insertion via [InsertionController], action row. No provider/DB work before first show.
 */
class ReactumKeyboardService : InputMethodService() {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var libraryClient: LibraryClient
    private lateinit var gridCache: GridCache
    private lateinit var insertion: InsertionController

    /** Platform seam for the "previous keyboard" button; behavior unit-tested via
     * [switchToPreviousKeyboard] (tap switches IMEs, picker fallback; long-press always picker). */
    private val imeSwitchDelegate =
        object : ImeSwitchDelegate {
            override fun switchToPreviousInputMethod(): Boolean =
                this@ReactumKeyboardService.switchToPreviousInputMethod()

            override fun showInputMethodPicker() {
                // InputMethodService.getInputMethodManager() is not public on this SDK;
                // the service lookup is the documented way to reach the manager.
                getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
            }
        }

    private var editorInfo: EditorInfo? = null

    // Compose state, not a plain var: onStartInputView's other updates are
    // structurally equal on a field-to-field switch (same image list, same tags,
    // loading already false), so nothing else invalidates the panel — a plain var
    // froze the surface at the first focus's classification (2026-12-27 device
    // pass: grid stayed up on a web password field after the omnibox focused it).
    var fieldState by mutableStateOf<FieldState>(FieldState.ClipboardFallback)
        private set

    // Panel state lives on the service so every onStartInputView re-triggers a load
    // (post-eviction re-shows must refresh, review finding 1).
    var images by mutableStateOf(emptyList<ImageMeta>())
        private set
    var tags by mutableStateOf(emptyList<String>())
        private set
    var loading by mutableStateOf(true)
        private set

    /** User column count (feature A), refreshed from the provider on each input-view start. */
    var gridColumns by mutableStateOf(LibraryClient.DEFAULT_GRID_COLUMNS)
        private set

    /** Keyboard-size step 0..3 (2026-12-27 decision), refreshed with the grid on each input-view start. */
    var keyboardHeightStep by mutableStateOf(LibraryClient.DEFAULT_KEYBOARD_HEIGHT_STEP)

    /** Grid row count 1..2 from the provider settings query (TODO item 1). */
    var keyboardRows by mutableStateOf(LibraryClient.DEFAULT_KEYBOARD_ROWS)
        private set

    /**
     * Resolved dark flag from the persisted ThemeMode (mvp-report gap 4), refreshed with
     * the grid on each input-view start; null = SYSTEM (follow the system theme).
     */
    var darkTheme by mutableStateOf<Boolean?>(null)
        private set

    /** Material You opt-in from the provider settings query; false = Reactum brand palette. */
    var wallpaperColors by mutableStateOf(false)
        private set

    override fun onCreateInputView(): View {
        // Compose's recomposer walk starts at the IMS panel root; tag the window tree
        // before the input view attaches so the walk finds an owner.
        tagWindowTreeOwners()
        libraryClient = LibraryClient(this)
        gridCache =
            GridCache(libraryClient, serviceScope) {
                ReactumImageLoader.get(this).memoryCache?.clear()
            }
        insertion = InsertionController(AndroidClipboard(this))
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
        lateinit var ssController: SavedStateRegistryController
        val owner =
            object :
                LifecycleOwner,
                SavedStateRegistryOwner {
                private val registry = LifecycleRegistry(this)
                override val lifecycle: Lifecycle get() = registry
                override val savedStateRegistry: SavedStateRegistry
                    get() = ssController.savedStateRegistry
            }
        ssController = SavedStateRegistryController.create(owner)
        // performAttach requires the lifecycle to still be INITIALIZED; go RESUMED after.
        ssController.performRestore(null)
        (owner.lifecycle as? LifecycleRegistry)?.currentState =
            Lifecycle.State.RESUMED
        // ViewTree*Owner helpers are runtime-only on this classpath; tag reflectively.
        val lcSet = reflectStatic("ViewTreeLifecycleOwner", "set", LifecycleOwner::class.java)
        val lcGet = reflectStatic("ViewTreeLifecycleOwner", "get")
        val ssSet =
            reflectStatic(
                "savedstate.ViewTreeSavedStateRegistryOwner",
                "set",
                SavedStateRegistryOwner::class.java,
            )
        val ssGet = reflectStatic("savedstate.ViewTreeSavedStateRegistryOwner", "get")
        if (lcSet == null || lcGet == null) return
        if (ssSet == null || ssGet == null) return

        fun tag(v: View) {
            if (lcGet.invoke(null, v) == null) lcSet.invoke(null, v, owner)
            if (ssGet.invoke(null, v) == null) ssSet.invoke(null, v, owner)
            if (v is ViewGroup) {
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
    ): Method? =
        runCatching {
            val prefix = if (className.startsWith("savedstate.")) "androidx.savedstate." else "androidx.lifecycle."
            Class
                .forName(prefix + className.removePrefix("savedstate."))
                .getMethod(
                    method,
                    View::class.java,
                    *(ownerType?.let { arrayOf(it) } ?: emptyArray()),
                )
        }.getOrNull()

    override fun onStartInputView(
        info: EditorInfo?,
        restarting: Boolean,
    ) {
        tagWindowTreeOwners()
        super.onStartInputView(info, restarting)
        editorInfo = info
        fieldState = fieldState(info?.contentMimeTypes?.toList().orEmpty(), info?.inputType ?: 0)
        serviceScope.launch {
            val columns = libraryClient.gridColumns()
            val dark = libraryClient.darkTheme()
            val wallpaper = libraryClient.wallpaperColors()
            val heightStep = libraryClient.keyboardHeightStep()
            val rows = libraryClient.keyboardRows()
            val metas = gridCache.show()
            images = metas
            // Chip order via [GridCache.tags] (TagOrdering: smart first alphabetical, then
            // manual in the persisted sortOrder) — 2026-12-27 fix: the service used to
            // re-derive the list with a flat `.sorted()`, diverging from the library chip row.
            tags = gridCache.tags()
            gridColumns = columns
            darkTheme = dark
            wallpaperColors = wallpaper
            keyboardHeightStep = heightStep
            keyboardRows = rows
            loading = false
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    @Composable
    private fun KeyboardRoot(service: ReactumKeyboardService) {
        val scope = rememberCoroutineScope()
        var activeTag by remember { mutableStateOf<String?>(null) }

        KeyboardPanel(
            images = service.images,
            tags = service.tags,
            activeTag = activeTag,
            fieldState = fieldState,
            loading = service.loading,
            gridColumns = service.gridColumns,
            keyboardHeightStep = service.keyboardHeightStep,
            rows = service.keyboardRows,
            onTagSelected = { tag ->
                activeTag = tag
                scope.launch {
                    val metas =
                        if (tag == null) {
                            service.gridCache.show()
                        } else {
                            // Union match (design decision 8): smart-tag names filter like manual ones.
                            service.gridCache.show().filter { tag in it.tags || tag in it.smartTags }
                        }
                    service.images = metas
                }
            },
            onImageTap = { meta -> insert(service, meta) },
            darkTheme = service.darkTheme,
            wallpaperColors = service.wallpaperColors,
            onHideKeyboard = { requestHideSelf(0) },
            onOpenApp = {
                startActivity(
                    Intent()
                        .setClassName(PACKAGE_NAME, "app.pjb.reactum.MainActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            onPreviousKeyboard = { switchToPreviousKeyboard(imeSwitchDelegate) },
            onShowImePicker = { imeSwitchDelegate.showInputMethodPicker() },
        )
    }

    private fun insert(
        service: ReactumKeyboardService,
        meta: ImageMeta,
    ) {
        val ic = currentInputConnection
        val info = editorInfo
        if (ic == null || info == null || fieldState == FieldState.Disabled) return
        serviceScope.launch {
            val result =
                service.insertion.commit(
                    ic = ic,
                    editorInfo = info,
                    uri = LibraryClient.fileUri(meta.refId),
                    name = meta.name,
                    mime = meta.mimeType,
                )
            when (result) {
                InsertResult.CopiedWithPrompt -> toast(getString(R.string.copied_prompt))
                InsertResult.Rejected -> toast(getString(R.string.rejected_message))
                InsertResult.Committed -> Unit
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
