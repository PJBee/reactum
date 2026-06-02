# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Step 4 — Compose in IME

## Wiring LifecycleOwner / ViewModelStoreOwner / SavedStateRegistryOwner to a non-Activity window

Compose requires three "Owner" interfaces on the view hierarchy to function:

1. **`ViewTreeLifecycleOwner`** — provides `Lifecycle` for lifecycle-aware effects
2. **`ViewTreeViewModelStoreOwner`** — provides `ViewModelStore` for `ViewModel` creation
3. **`ViewTreeSavedStateRegistryOwner`** — provides `SavedStateRegistry` for state restoration

`AppCompatActivity`, `FragmentActivity`, and `Fragment` implement these automatically. `InputMethodService` does **not**.

### Approach 1: Implement on the service directly (simplest)

Make the `InputMethodService` implement all three interfaces, then set them on the **decor view** of the IME window (not on the ComposeView itself — see gotchas below):

```kotlin
class IMEService : InputMethodService(),
    LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle = lifecycleRegistry

    private val viewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore = viewModelStore

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateRegistry.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    override fun onCreateInputView(): View {
        return ComposeKeyboardView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed())
        }
    }
}
```

**Critical**: `SavedStateRegistryController.performRestore(null)` **must** be called before the first composition, otherwise Compose throws:
```
java.lang.IllegalStateException: You can consumeRestoredStateForKey only after super.onCreate of corresponding component
```

### Approach 2: Use `ServiceLifecycleDispatcher` (recommended)

`androidx.lifecycle:lifecycle-service` provides `ServiceLifecycleDispatcher` which properly dispatches lifecycle events from Service callbacks to the `LifecycleRegistry`:

```kotlin
@Suppress("LeakingThis")
abstract class ComposedInputMethodService : InputMethodService(),
    LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    abstract fun onCreateInputComposeView(): AbstractComposeView

    private val lifecycleDispatcher = ServiceLifecycleDispatcher(this)
    override val lifecycle: Lifecycle = lifecycleDispatcher.lifecycle
    override val viewModelStore = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

    @CallSuper override fun onCreate() {
        lifecycleDispatcher.onServicePreSuperOnCreate()
        super.onCreate()
        savedStateRegistryController.performRestore(null)
    }

    @CallSuper override fun onBindInput() {
        lifecycleDispatcher.onServicePreSuperOnBind()
        super.onBindInput()
    }

    @CallSuper override fun onDestroy() {
        lifecycleDispatcher.onServicePreSuperOnDestroy()
        super.onDestroy()
    }

    @CallSuper override fun onCreateInputView(): View {
        val view = onCreateInputComposeView().apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(lifecycle))
        }
        window?.window?.decorView?.let { decorView ->
            decorView.setViewTreeLifecycleOwner(this)
            decorView.setViewTreeViewModelStoreOwner(this)
            decorView.setViewTreeSavedStateRegistryOwner(this)
        }
        return view
    }
}
```

**Dependencies required:**
- `androidx.compose.ui:ui`
- `androidx.lifecycle:lifecycle-common`
- `androidx.lifecycle:lifecycle-viewmodel`
- `androidx.lifecycle:lifecycle-service`
- `androidx.savedstate:savedstate`

## `setViewTreeXxxOwner` extensions — must set on decor view, not ComposeView

### The critical gotcha

Compose looks for `ViewTreeLifecycleOwner` on the **Window's `DecorView`**, not on the `ComposeView` itself. This changed in Compose `alpha-12` / `beta-01`.

**Wrong** (works in alpha-01 through alpha-11, breaks in beta-01+):
```kotlin
ComposeView(context).apply {
    setViewTreeLifecycleOwner(this, this@IMEService)
    setContent { ... }
}
```

**Correct** (all versions):
```kotlin
val view = ComposeView(this).apply { setContent { ... } }
window?.window?.decorView?.let { decorView ->
    decorView.setViewTreeLifecycleOwner(this)
    decorView.setViewTreeViewModelStoreOwner(this)
    decorView.setViewTreeSavedStateRegistryOwner(this)
}
return view
```

Error when done wrong:
```
java.lang.IllegalStateException: ViewTreeLifecycleOwner not found from DecorView@aaf805f[InputMethod]
```

### Setting on the ComposeView directly also works but is redundant

Setting the owners on the `ComposeView` itself (not the decor view) also works because Compose walks up the view tree. However, the **decor view approach is the canonical pattern** used in all working examples and is required for the `WindowRecomposer` to find the lifecycle.

## `AbstractComposeView` inside an IME window

### Two patterns

**Pattern A — Extend `AbstractComposeView` directly:**
```kotlin
class KeyboardView(context: Context) : AbstractComposeView(context) {
    @Composable
    override fun Content() {
        // keyboard UI
    }
}
```

**Pattern B — Use `ComposeView` with `setContent`:**
```kotlin
override fun onCreateInputView(): View {
    return ComposeView(this).apply {
        setContent { Keyboard() }
    }
}
```

### `ViewCompositionStrategy` choice

Two strategies are relevant for IME:

| Strategy | Behavior |
|----------|----------|
| `DisposeOnViewTreeLifecycleDestroyed()` | Disposes composition when the view's `ViewTreeLifecycleOwner` lifecycle goes to `DESTROYED`. This is the **default** and works because the decor view's lifecycle is tied to the IME window. |
| `DisposeOnLifecycleDestroyed(lifecycle)` | Disposes when the explicitly-provided `Lifecycle` goes to `DESTROYED`. Useful when you have a separate lifecycle object. |

For IME, `DisposeOnViewTreeLifecycleDestroyed()` is preferred because it uses the view tree's automatically-discovered lifecycle owner (the decor view).

## Common gotchas

### 1. Window tokens

IME windows are added via `InputMethodService.window.addView()`, not through a regular `Activity` window. The window token is provided by the system. Compose's `WindowRecomposer` uses `ViewTreeLifecycleOwner` on the `DecorView` to create a lifecycle-aware `Recomposer`. This works because `InputMethodService.window` returns a `Window` whose `DecorView` is the root.

### 2. Recomposition on `onStartInputView` / `onFinishInputView`

The IME lifecycle does **not** automatically map to Android lifecycle events. You must manually advance the `LifecycleRegistry`:

```kotlin
override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(editorInfo, restarting)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
}

override fun onFinishInputView(finishingInput: Boolean) {
    super.onFinishInputView(finishingInput)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
}
```

Without this, Compose will never enter `STARTED`/`RESUMED` state and effects like `LaunchedEffect` will not fire.

### 3. Theme propagation

The IME window does **not** inherit the host app's `Activity` theme. You must:

- Define your own Compose theme in the IME (don't rely on `LocalContext.current.activity.theme`)
- Use `ContextThemeWrapper` if you need a specific Android theme for the IME window
- Apply edge-to-edge manually in the IME: `enableEdgeToEdge()` in the host `Activity` does **not** propagate to the IME — the IME must call it on its own window

### 4. `ViewModelStore` lifetime

A plain `ViewModelStore()` lives as long as the `InputMethodService` instance. This means ViewModels survive `onStartInputView`/`onFinishInputView` cycles but are **not** automatically cleared on configuration changes (IMEs don't have configuration changes in the traditional sense). If you need per-field ViewModel separation, manage it manually.

### 5. `SavedStateRegistry` ordering

`performRestore()` must be called in `onCreate()` **before** the first call to `onCreateInputView()`. If `onCreateInputView()` is called before `performRestore()`, Compose's `DisposableUiSavedStateRegistry` will throw when trying to consume restored state.

### 6. `@Suppress("LeakingThis")` with `ServiceLifecycleDispatcher`

When using `ServiceLifecycleDispatcher` as a `private val` in the abstract base class, the `this` reference is available before `super.onCreate()`, which can leak the partially-constructed object. The `@Suppress("LeakingThis")` annotation is needed because `ServiceLifecycleDispatcher` stores a reference to the service in its constructor. This is safe because the dispatcher only uses the lifecycle for internal event dispatching.

### 7. IME process isolation

IMEs run in their own process (by default). This means:
- `Application` context is different from the host app's process
- `ViewModelStore` is per-IME-process, not shared with host app
- Any shared state must use `DataStore`, `Room`, or `ContentProvider`

## References

- [SO: InputMethodService with Jetpack Compose](https://stackoverflow.com/questions/65755763/inputmethodservice-with-jetpack-compose-composeview-causes-composed-into-the) — Yannick's accepted solution
- [SO: Keyboard with Jetpack Compose broken by beta-01](https://stackoverflow.com/questions/66446062/keyboard-with-jetpack-compose-was-broken-by-compose-beta-01-viewtreelifecycleow) — ianhanniballake's answer on decor view requirement
- [Gist: ComposedInputMethodService.kt](https://gist.github.com/LennyLizowzskiy/51c9233d38b21c52b1b7b5a4b8ab57ff) — `ServiceLifecycleDispatcher` base class pattern
- [Medium: Jetpack Compose Custom System Wide Keyboard](https://medium.com/@itsuki.enjoy/jetpack-compose-custom-system-wide-keyboard-248da4ff8de4) — manual `LifecycleRegistry` approach
- [Jetpack Savedstate 1.5.0-rc01 (May 2026)](https://developer.android.com/jetpack/androidx/releases/savedstate) — factory functions for `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner` added in 1.5.0-rc01
- [Compose Interop Guide](https://developer.android.com/jetpack/compose/interop) — Compose in View hierarchy
