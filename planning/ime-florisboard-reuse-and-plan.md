# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Reactum IME — FlorisBoard Reuse Analysis & Image-Insertion Implementation Plan

> Generated: 2026-06-01
> Source repos studied: `~/Projects/florisboard` (FlorisBoard), this repo (Reactum, branch `ime-research`)
> Scope: Phase 09 — a **basic** IME whose only job is to insert images from the app's library.
> Companion to: [1780327658141-beacon-flank.md](1780327658141-beacon-flank.md), [phases/09-ime-service.md](phases/09-ime-service.md), [research/compose-in-ime.md](research/compose-in-ime.md), [research/ime-best-practices.md](research/ime-best-practices.md), [research/florisboard-references.md](research/florisboard-references.md)

---

## Part A — What FlorisBoard Has That We Can Reuse

FlorisBoard is a full soft keyboard: layout engine, NLP, gesture typing, clipboard history, Snygg theming, subtypes, extensions. **The vast majority of it is irrelevant** to an image-picker IME. The valuable, custom (non-Compose) parts are a small set of plumbing files that solve the hard "Compose inside an `InputMethodService`" and "insert an image into the host app" problems. Below is the verdict for each.

### A.1 — Reuse directly (port + adapt)

| FlorisBoard file | What it solves | Reuse verdict for Reactum |
|---|---|---|
| `ime/lifecycle/LifecycleInputMethodService.kt` | Bridges IME callbacks → Compose-required `LifecycleOwner`/`ViewModelStoreOwner`/`SavedStateRegistryOwner`. Uses a **manual `LifecycleRegistry`** and an `installViewTreeOwners()` that sets the view-tree owners on the **decor view**. Maps `onWindowShown→ON_RESUME`, `onWindowHidden→ON_PAUSE`. | **Adopt this approach over our current one.** See §B — our existing `lib/compose/.../ime/LifecycleInputMethodService.kt` uses `ServiceLifecycleDispatcher`, which never advances past `STARTED` on window-shown, and is missing `installViewTreeOwners()`. FlorisBoard's manual-registry version is simpler and correct for IMEs. |
| `ime/editor/EditorInstance.kt` → `commitClipboardItem()` (lines ~305–334) | **The crown jewel.** The exact, working recipe for inserting an image into the host app: build `InputContentInfoCompat(uri, ClipDescription(label, mimeTypes), null)`, `ic.finishComposingText()`, then `InputConnectionCompat.commitContent(ic, editorInfo, info, INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`. | **Port the image branch almost verbatim** into our `EditorInstance`. This is the canonical content-insertion path. |
| `ime/window/ImeRootView.kt` | `AbstractComposeView` subclass that is the native→Compose bridge: provides IME-specific `CompositionLocal`s, wraps in theme + localized resources, forces root `LayoutDirection.Ltr`. | **Reuse the structure** for our `ImeRootView`. Strip Snygg/window-controller locals; keep the AbstractComposeView + CompositionLocalProvider + theme-wrap shape. |
| `ime/input/InputFeedbackController.kt` → `performHapticFeedback()` (lines ~115–143) | Haptics done right: `view.performHapticFeedback(KEYBOARD_TAP, FLAG_IGNORE_VIEW_SETTING or FLAG_IGNORE_GLOBAL_SETTING)` with a vibrator fallback. | **Port the haptic mechanism** (not the whole prefs-driven class). We already declare a trivial `InputFeedbackController` interface in `source/api`; back it with this mechanism. |

### A.2 — Copy small standalone helpers (no FlorisBoard dependency graph)

These are self-contained Kotlin/Compose extension files in `lib/android` and `lib/compose`. Copy only what a referenced function needs.

| FlorisBoard helper | Function(s) worth copying | Note |
|---|---|---|
| `lib/android/.../Context.kt` | `systemServiceOrNull(KClass)` | Used by feedback controller. |
| `lib/android/.../Vibrator.kt` | `Context.systemVibratorOrNull()`, `Vibrator.vibrate(duration, strength, factor)` | For haptic fallback. |
| `lib/android/.../AndroidVersion.kt` | `ATLEAST_API27_O_MR1` etc. | Tiny version-guard constants. Optional — inline `Build.VERSION` checks are fine for a basic IME. |
| `lib/compose/.../ScrollableModifiers.kt` | `Modifier.florisScrollbar(...)` | Nice-to-have scrollbar for the picker grid. Optional. |
| `lib/compose/.../Resources.kt` | `ProvideLocalizedResources`, `ProvideActualLayoutDirection` | Only needed if we force root LTR like FlorisBoard. For a single-locale basic IME we can **skip** and rely on default layout direction. |

### A.3 — Study for pattern, do NOT port wholesale

| FlorisBoard file | Why study it | Why not port |
|---|---|---|
| `ime/media/MediaInputLayout.kt`, `ime/media/emoji/EmojiPaletteView.kt` | Closest analog to our image picker: a scrollable grid of tappable items that commit content on tap. Good reference for grid + tap-to-insert ergonomics. | We already have `lib:compose`'s `ImageGridList`, `AppAsyncImage`, `TagChipRow`. No need for FlorisBoard's emoji-specific code. |
| `FlorisImeService.kt` (`onCreate`, `onCreateInputView`, `onStartInputView`) | Reference for the service skeleton: `WindowCompat.setDecorFitsSystemWindows(window.window!!, false)` for edge-to-edge, `installViewTreeOwners()` ordering, adding the root view to `android.R.id.content`. | The real service is 500+ lines of keyboard/subtype/NLP wiring. We need ~60 lines. |

### A.4 — Do NOT touch

- **Snygg theming** (`lib/snygg`, `ime/theme/*`) — a runtime CSS-like stylesheet engine. Massive overkill; Reactum uses Material 3 Expressive already.
- **KeyboardManager / LayoutManager / NLP / subtypes / clipboard history / extensions** — all keyboard-domain machinery we don't need.
- **`ime/window/ImeInsets.kt`, `ImeSystemUi.kt`, `ImeWindowController.kt`** (combined ~950 lines) — sophisticated keyboard sizing/insets/one-handed logic. For a fixed-height image panel we just need `WindowCompat.setDecorFitsSystemWindows(... false)` + Compose `navigationBarsPadding()`/`imePadding()`. **Skip entirely.**

---

## Part B — Reconcile Our Existing Plumbing First (important)

We already have partial IME plumbing in `lib:compose` that **diverges from FlorisBoard and has a latent bug**:

- [`lib/compose/.../ime/LifecycleInputMethodService.kt`](lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/ime/LifecycleInputMethodService.kt) uses `ServiceLifecycleDispatcher`. That dispatcher maps the **Service** lifecycle (create/start-command/destroy), **not** the IME window's shown/hidden transitions. As a result the lifecycle never reaches `RESUMED`, so `LaunchedEffect`/`collectAsState` inside the picker may never run. It also lacks `installViewTreeOwners()`, and `setupComposeView()` is a no-op stub.
- [`lib/compose/.../ime/ImeComposeRoot.kt`](lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/ime/ImeComposeRoot.kt) defines `AbstractComposeRoot` + `LocalImageBrowser`/`LocalEditorInstance`/`LocalInputFeedbackController`. `LocalEditorInstance` is typed `Any?` (placeholder).

**Decision baked into the prompts below:** rewrite `LifecycleInputMethodService` to FlorisBoard's manual-`LifecycleRegistry` form (handling `onWindowShown`/`onWindowHidden`), keep `AbstractComposeRoot`/locals but give `LocalEditorInstance` a real type. The prompts call this out explicitly so the implementing agent doesn't blindly build on the buggy version.

---

## Part C — Atomic Implementation Prompts

Each prompt is self-contained and ordered. Feed them one at a time. They assume phases 00–08 are complete (data layer, `source/api`, `lib:compose` primitives, companion app all exist). Reference files are given as absolute repo paths. Build after each prompt where noted.

> Conventions for the implementing agent: package root is `app.pjb.reactum`; app module is `:app`; min SDK 28; Compose + Material 3; Koin for DI; the FlorisBoard repo is checked out at `~/Projects/florisboard` for reference only — **do not** add a dependency on it, copy code by hand.

### Prompt 1 — Fix the lifecycle base class

```
In module lib:compose, rewrite
lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/ime/LifecycleInputMethodService.kt
to use a MANUAL androidx.lifecycle.LifecycleRegistry instead of ServiceLifecycleDispatcher,
following the pattern in ~/Projects/florisboard/app/src/main/kotlin/dev/patrickgold/florisboard/ime/lifecycle/LifecycleInputMethodService.kt.

Requirements:
- open class LifecycleInputMethodService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner
- lazy LifecycleRegistry, lazy ViewModelStore, lazy SavedStateRegistryController.
- onCreate(): super.onCreate(); savedStateRegistryController.performRestore(null);
  handleLifecycleEvent(ON_CREATE) then ON_START.
- Add fun installViewTreeOwners() that gets window!!.window!!.decorView and calls
  setViewTreeLifecycleOwner(this), setViewTreeViewModelStoreOwner(this), setViewTreeSavedStateRegistryOwner(this).
- onWindowShown(): super then handleLifecycleEvent(ON_RESUME).
- onWindowHidden(): super then handleLifecycleEvent(ON_PAUSE).
- onDestroy(): super then ON_STOP, ON_DESTROY; clear viewModelStore.
- Remove the old ServiceLifecycleDispatcher fields and the no-op setupComposeView() stub.
Make sure it compiles. Do not change any other file.
```

### Prompt 2 — Give the editor composition-local a real type

```
In lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/ime/ImeComposeRoot.kt, the
LocalEditorInstance composition local is currently typed staticCompositionLocalOf<Any?>.
Introduce a small interface so it is type-safe:

Create source/api/src/main/kotlin/app/pjb/reactum/source/api/ImageCommitter.kt:
  interface ImageCommitter {
      // Returns true if the image was inserted via commitContent, false if caller should fall back.
      suspend fun commitImage(uri: android.net.Uri, mimeType: String): Boolean
      fun deleteBackward()
  }

Then change LocalEditorInstance to staticCompositionLocalOf<ImageCommitter?> { null } and update
the AbstractComposeRoot.getEditorInstance() abstract return type to ImageCommitter?.
Update imports. Compile lib:compose and source:api.
```

### Prompt 3 — Port the haptic feedback mechanism

```
We have a trivial interface source/api/.../InputFeedbackController.kt with fun triggerHapticFeedback().
Create a concrete implementation in the :app module:
app/src/main/kotlin/app/pjb/reactum/ime/AppInputFeedbackController.kt

It takes the InputMethodService instance. triggerHapticFeedback() should reproduce the haptic
mechanism from ~/Projects/florisboard/app/.../ime/input/InputFeedbackController.kt (performHapticFeedback
section ~lines 115-143), simplified (no prefs, no audio):
- Get ims.window?.window?.decorView; if null, return.
- Call decorView.performHapticFeedback(
      HapticFeedbackConstants.KEYBOARD_TAP,
      HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
- If that returns false, fall back to the system Vibrator (a short ~30ms one-shot using
  VibrationEffect.createOneShot on API 26+).
Keep it ~40 lines, no FlorisBoard dependency. Compile :app.
```

### Prompt 4 — Create `method.xml`

```
Create app/src/main/res/xml/method.xml for the Reactum IME, modeled on
~/Projects/florisboard/app/src/main/res/xml/method.xml but minimal:

<input-method xmlns:android="..."
    android:settingsActivity="app.pjb.reactum.ui.MainActivity"
    android:supportsSwitchingToNextInputMethod="true">
    <subtype
        android:label="@string/app_name"
        android:imeSubtypeMode="keyboard"
        android:imeSubtypeLocale="en_US"
        android:isAsciiCapable="false"/>
</input-method>

Do not add inline-suggestions support. Verify @string/app_name exists in app/src/main/res/values/strings.xml.
```

### Prompt 5 — `EditorInstance` (the insertion engine)

```
Create app/src/main/kotlin/app/pjb/reactum/ime/EditorInstance.kt implementing the ImageCommitter
interface (from source:api). It wraps the IME's input connection.

Constructor takes the InputMethodService (or a () -> InputConnection? and a () -> EditorInfo? supplier).
Reference the working recipe in ~/Projects/florisboard/app/.../ime/editor/EditorInstance.kt
commitClipboardItem() IMAGE branch (~lines 305-334).

Implement:
- fun supportsImageMime(): Boolean
    Use androidx.core.view.inputmethod.EditorInfoCompat.getContentMimeTypes(editorInfo). Return false
    if the array is empty (host does not accept rich content). Optionally check that at least one entry
    is image/* via ClipDescription.compareMimeTypes.
- override suspend fun commitImage(uri: Uri, mimeType: String): Boolean
    val ic = currentInputConnection ?: return false
    if (!supportsImageMime()) return false
    ic.finishComposingText()
    val info = InputContentInfoCompat(uri, ClipDescription("reactum image", arrayOf(mimeType)), null)
    val flags = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
    return InputConnectionCompat.commitContent(ic, currentEditorInfo, info, flags, null)
- override fun deleteBackward()
    If there is a selection, ic.commitText("", 1); else ic.deleteSurroundingText(1, 0).

Use currentInputConnection / currentInputEditorInfo from the service. Compile :app.
```

### Prompt 6 — Clipboard fallback helper

```
Create app/src/main/kotlin/app/pjb/reactum/ime/ClipboardImageFallback.kt with a single function:
fun copyImageToClipboard(context: Context, uri: Uri, mimeType: String)
that builds a ClipData via ClipData.newUri(context.contentResolver, "image", uri) and sets it on the
ClipboardManager system service. This is the fallback for host fields that do not accept commitContent
(supportsImageMime() == false). Compile :app.
```

### Prompt 7 — The picker screen (Compose)

```
Create app/src/main/kotlin/app/pjb/reactum/ime/PickerScreen.kt — a single-screen composable for the IME
(no internal navigation). Reuse existing lib:compose primitives; do NOT build a new grid.

Read composition locals from ImeComposeRoot: LocalImageBrowser, LocalEditorInstance (ImageCommitter?),
LocalInputFeedbackController.

Layout (top to bottom), fixed-height panel (~40% screen height; use a fixed dp or fraction):
1. A TagChipRow (existing) for OR-filtering, only shown if there are tags.
2. ImageGridList (existing) in grid mode, fed images from the ImageBrowser/repository, with
   onImageClick = ::onImageTap and NO onReorder (read-only here).
3. A bottom action row: a "switch IME" icon button (calls onSwitchIme), an "open companion app" button
   (launches MainActivity), and a backspace button (see Prompt 8).

onImageTap(image): launch a coroutine on a remembered scope:
   - materialize the image to a FileProvider content Uri (use existing ImageFileStore / FileProvider authority).
   - feedback.triggerHapticFeedback()
   - val ok = editor.commitImage(uri, image.mimeType)
   - if (!ok) { copyImageToClipboard(context, uri, mime); show a Snackbar "Copied — long-press to paste" }

Add a BackHandler { } that requests the IME to hide (delegate; do not consume host back navigation otherwise).
Handle the empty-library state with a friendly message + button to open the companion app.
Apply Modifier.navigationBarsPadding() / imePadding() to respect insets. Compile :app.
```

### Prompt 8 — Backspace button with long-press repeat

```
Create app/src/main/kotlin/app/pjb/reactum/ime/BackspaceButton.kt — a composable IconButton that:
- On tap: editor.deleteBackward() + feedback.triggerHapticFeedback().
- On long-press: start a coroutine loop that calls deleteBackward() with an initial 400ms delay then
  ~50ms cadence, until the press is released or cancelled.
Use Modifier.pointerInput with detectTapGestures(onPress = { tryAwaitRelease() ... }) or awaitPointerEventScope.
Take editor: ImageCommitter and feedback: InputFeedbackController? as parameters. Compile :app.
```

### Prompt 9 — The IME root view (AbstractComposeView bridge)

```
Create app/src/main/kotlin/app/pjb/reactum/ime/ImeRootView.kt, modeled on
~/Projects/florisboard/app/.../ime/window/ImeRootView.kt but simplified (no Snygg, no window controller).

class ImeRootView(
    context: Context,
    private val imageBrowser: ImageBrowser,
    private val editor: ImageCommitter,
    private val feedback: InputFeedbackController,
) : AbstractComposeView(context) {
    init { layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT) }
    @Composable override fun Content() {
        AppTheme {
            CompositionLocalProvider(
                LocalImageBrowser provides imageBrowser,
                LocalEditorInstance provides editor,
                LocalInputFeedbackController provides feedback,
            ) { PickerScreen() }
        }
    }
}

(AppTheme and the Local* providers already exist in lib:compose. You may instead subclass the existing
AbstractComposeRoot if cleaner — pick one and be consistent.) Compile :app.
```

### Prompt 10 — The IME service

```
Create app/src/main/kotlin/app/pjb/reactum/ime/ReactumImeService.kt extending the (now fixed)
LifecycleInputMethodService from lib:compose. Reference ~/Projects/florisboard/app/.../FlorisImeService.kt
for onCreate / onCreateInputView ordering, but keep it minimal.

- Resolve dependencies via Koin (ImageRepository / ImageBrowser, ImageSourceRegistry as needed) using
  the existing app DI setup. Build EditorInstance(this) and AppInputFeedbackController(this) lazily.
- onCreate(): super.onCreate(); WindowCompat.setDecorFitsSystemWindows(window.window!!, false) for edge-to-edge.
- onCreateInputView(): super.installViewTreeOwners(); construct ImeRootView(this, imageBrowser, editor, feedback)
  and return it (or, following Floris, add it to android.R.id.content and return null — prefer simply RETURNING
  the ImeRootView for simplicity).
- onStartInputView(info, restarting): super; refresh the editor's current EditorInfo so supportsImageMime()
  is accurate for this field.
- onFinishInputView(finishingInput): super; release/clear any per-field state.
Compile :app.
```

### Prompt 11 — Register the service in the manifest

```
Edit app/src/main/AndroidManifest.xml to declare the IME service, modeled on the <service> block in
~/Projects/florisboard/app/src/main/AndroidManifest.xml:

<service
    android:name=".ime.ReactumImeService"
    android:label="@string/app_name"
    android:permission="android.permission.BIND_INPUT_METHOD"
    android:exported="true">
    <intent-filter>
        <action android:name="android.view.InputMethod"/>
    </intent-filter>
    <meta-data android:name="android.view.im" android:resource="@xml/method"/>
</service>

Ensure a <queries> or FileProvider authority is already present for sharing image URIs (it is, from Phase 07).
Build the :app debug APK and confirm it assembles.
```

### Prompt 12 — Manual verification checklist (no code)

```
Produce a short manual test checklist for the IME (do not write code). It must cover:
1. Build & install debug APK; enable "Reactum" in system Settings > Languages & input; switch to it.
2. In Gmail/Messages (commitContent-capable): tapping a library image inserts it inline.
3. In a plain EditText (e.g. a notes app search box, no rich content): tapping shows the
   "Copied — long-press to paste" Snackbar and the image is on the clipboard.
4. Backspace tap deletes one char; long-press repeat-deletes.
5. "Switch IME" returns to the previous keyboard; "Open app" launches MainActivity.
6. Edge-to-edge: panel respects the navigation bar; no content under the system bars.
7. Empty library shows the friendly empty state.
Note expected vs actual for each.
```

---

## Part D — Risk Notes & Gotchas (carry into implementation)

1. **Lifecycle ordering** — `savedStateRegistryController.performRestore(null)` MUST run in `onCreate()` before `onCreateInputView()`, and `installViewTreeOwners()` must be set on the **decor view** before first composition. Both are handled by Prompts 1 + 10 if the ordering is preserved.
2. **`commitContent` requires the host to advertise MIME types** — always gate on `EditorInfoCompat.getContentMimeTypes(...)` being non-empty (Prompt 5). Empty ⇒ go straight to clipboard fallback (Prompt 6/7).
3. **Process isolation** — the IME runs in its own process; it can't share in-memory state with the companion app. All data must come through Room/DataStore/FileProvider. Koin must be initialized in the IME process too (the `Application.onCreate` runs per process, so this is automatic if DI is set up in `ReactumApplication`).
4. **FileProvider read grant** — the URI handed to `commitContent` must be a `FileProvider` content URI; `INPUT_CONTENT_GRANT_READ_URI_PERMISSION` makes the system grant the host temporary read access. Don't pass `file://` URIs.
5. **Don't over-engineer insets** — skip FlorisBoard's `ImeWindowController`/`ImeInsets`. `setDecorFitsSystemWindows(false)` + `navigationBarsPadding()`/`imePadding()` in the picker is enough for a fixed panel.
6. **Predictive back** — let the system dismiss the IME; the in-picker `BackHandler` should only hide the IME, never try to manage the host app's back stack.

---

## Part E — Licensing & Attribution

### E.1 — Project license: **GPL-3.0-or-later** (recommended)

Reactum's goals are: open source, distributed via F-Droid and/or a public repo, **and** sold on the Play Store for a nominal fee ($1–3). GPLv3 fits all three:

- **F-Droid + paid Play Store is a proven model.** The source is public, so anyone *can* build it for free; people still pay on Play Store for convenient install/auto-updates and to support the author (cf. AntennaPod, Syncthing-Fork). The GPL explicitly permits charging money for copies. F-Droid hosts the gratis build; Play Store carries the paid build of the **same** source.
- **GPLv3 is compatible with the reused FlorisBoard (Apache 2.0) code.** Apache 2.0 → GPLv3 is a **one-way** compatibility: Apache-licensed code may be incorporated into a GPLv3 project (the combined work is GPLv3; Apache portions keep their own headers/NOTICE). ⚠️ Apache 2.0 is **incompatible with GPLv2-only** — so copyleft here must be **v3**, never v2.
- **Copyleft deters closed-source commercial clones.** The real risk to a paid OSS app is a competitor repackaging it as a proprietary product; GPLv3 forces any redistributor to also ship GPLv3 source, removing that incentive. A permissive license would allow it.
- **As sole copyright holder, GPL constrains others, not you.** You retain the unrestricted right to also sell, relicense, or dual-license.

**Alternatives:** choose **Apache 2.0** if you want maximum adoption / the option to make a proprietary fork yourself and don't care about closed clones (simplest, matches FlorisBoard). **Do not** use AGPLv3 — it targets network/server software; an IME isn't a network service, and AGPL tends to deter contributors.

**Branding is separate from the code license.** No code license grants trademark rights (Apache §6 and GPL both exclude marks). Stop Play Store *listing* clones by keeping the **"Reactum" name and the app icon/logo** as your own mark (rely on Play's anti-impersonation policy), and keep distinctive branding assets out of what you present as freely-licensed.

> **Monetization:** the chosen model is **open-core** — GPLv3 community edition + closed premium modules in the paid edition. See §E.4–E.6 for the module structure, F-Droid/Play split, and the CLA requirement.

### E.2 — Apache 2.0 compliance for reused FlorisBoard code

Because Prompts 1, 3, 5, and 9 port/adapt real FlorisBoard source, satisfy Apache 2.0:

1. **Retain the license header** on files copied substantially intact (the `Copyright ... The FlorisBoard Contributors` + Apache 2.0 block). For heavily-rewritten files, add `// Adapted from FlorisBoard (https://github.com/florisboard/florisboard), licensed under Apache 2.0. Modified by the Reactum authors.` — this also satisfies the §4(b) "state your changes" requirement.
2. **Ship the Apache 2.0 license text** (`third_party/Apache-2.0.txt`) and a `NOTICE` file attributing FlorisBoard, surfaced in-app (an "Open source licenses" entry in the existing Settings screen) and as the root `NOTICE` in the repo.
3. **No FlorisBoard marks** — attribution in comments/credits is fine; don't imply endorsement (§6).

### E.3 — Prompt 13 — Add licensing & attribution

```
Add project licensing and third-party attribution to the repo and app.

1. Add a top-level LICENSE file containing the full GNU General Public License v3.0 text
   (from https://www.gnu.org/licenses/gpl-3.0.txt). Add a "## License" section to README
   stating "Reactum is licensed under GPL-3.0-or-later" and noting it incorporates code from
   FlorisBoard (Apache 2.0).

2. Add the Apache License 2.0 text at third_party/Apache-2.0.txt, and a root NOTICE file
   with the attribution: "Portions of this software are adapted from FlorisBoard
   (https://github.com/florisboard/florisboard), Copyright The FlorisBoard Contributors,
   licensed under the Apache License, Version 2.0." (Add a FlorisBoard entry to NOTICE
   when that code actually lands.)

3. On every Reactum source file that was ported from FlorisBoard (the lifecycle service, the
   EditorInstance image-commit logic, AppInputFeedbackController, ImeRootView), add a top-of-file
   comment: "Adapted from FlorisBoard (Apache 2.0). Modified by the Reactum authors." If a file is
   a near-verbatim copy, instead retain the original Apache 2.0 header block.

4. Add an "Open source licenses" entry to the existing Settings screen
   (app/src/main/kotlin/app/pjb/reactum/ui/... Settings) that opens a screen listing Reactum's
   license (GPL-3.0-or-later) and third-party attributions (FlorisBoard — Apache 2.0, plus any
   other OSS deps). A simple scrollable text screen is fine; do NOT add a heavy licenses library.

Do NOT change the "Reactum" name or app icon — those are retained as branding, not GPL-licensed assets.
Compile :app.
```

### E.4 — Open-core monetization model (GPLv3 core + closed premium modules)

Reactum follows an **open-core** model: most of the app is open source under GPLv3, while paid premium features are kept proprietary. This is a legitimate, established use of GPL (cf. MySQL, Qt, GitLab) and is legal **because you are the sole copyright holder** — GPL constrains *other* redistributors, not you, so you may ship a proprietary edition combining your GPL core with closed modules.

**Structure:**

| Edition | Contents | License | Channel |
|---|---|---|---|
| **Community** | IME service, local library, base picker UI, `source/api`, `source/local` | GPL-3.0-or-later | F-Droid + public repo |
| **Full / Pro** | Community core **+** closed premium modules (e.g. online image sources via the `source/api` plugin seam — Tenor/Giphy/Unsplash — cloud sync, advanced theming) | Proprietary (combined work, shipped by you) | Play Store (paid) |

**Rules that make this work:**

1. **Premium code must live in separate modules that are NOT in the public/F-Droid repo.** A paywall inside fully-open source is bypassable by recompiling (the open license grants that right). Only code that is *closed* (absent from the public source) — or server-gated — actually *enforces* payment.
2. **The `source/api` contract is the premium seam.** It was already designed for out-of-tree providers; premium sources slot in as closed modules depending only on `source/api`.
3. **F-Droid build excludes the proprietary modules** (community edition only). Play Store build includes them.
4. **You must own 100% of the GPL core's copyright** to keep shipping proprietary combinations — which makes the CLA below mandatory once you accept outside contributions.

### E.5 — Contributor licensing: CLA required (not DCO)

Because the open-core model depends on you being able to relicense the core into a proprietary edition, every external contribution to the GPL core must grant you that relicensing right. A plain **DCO** (`Signed-off-by` sign-off) is **insufficient** — it only certifies provenance and grants no rights beyond the project license. You need a **license-grant CLA** (Apache-ICLA-style: contributor keeps copyright but grants you a perpetual, irrevocable license *including the right to relicense/sublicense*), or a full copyright assignment.

**Status today:** as the sole author you own everything and can dual-license freely — **no action needed yet.** The CLA only becomes necessary the moment you accept your first outside pull request. Set it up *before* then.

### E.6 — Prompt 14 — Set up CLA before first external contribution

```
(Run this only when the repo is about to accept outside contributions — not required while the
project is single-author.)

Set up contributor licensing for the GPLv3 open-core project so the maintainer retains the right
to relicense contributions into the proprietary Play Store edition.

1. Add CLA.md at repo root: a license-grant Individual CLA (model it on the Apache Individual CLA).
   It must state the contributor retains copyright but grants the maintainer a perpetual, worldwide,
   irrevocable, sublicensable copyright AND patent license to the contribution, expressly including
   the right to relicense it (i.e. include it in proprietary/commercial builds). Include a
   representation that the contribution is the contributor's original work or that they have rights
   to submit it. Add a short corporate-CLA note for employer-owned contributions.
   Do NOT use a bare DCO — it does not grant relicensing rights and is insufficient for open-core.

2. Add a "Contributing" section to README (or CONTRIBUTING.md) explaining: project is GPL-3.0-or-later,
   contributions require signing the CLA, and why (to allow the proprietary edition).

3. Configure the CLA Assistant GitHub Action/bot (or Linux Foundation EasyCLA) so first-time
   contributors must sign once before their PR can be merged; record signatures in the repo or the
   bot's store.

Do not change any application code. This is repo/governance configuration only.
```

### E.7 — Prompt 15 — Apply SPDX headers & header check

> ⚠️ **Superseded.** Full REUSE compliance was dropped as too heavyweight for a solo
> open-core project. Current approach: SPDX headers on source files (auto-inserted via the
> psioniq psi-header VSCodium extension) + a lightweight CI/pre-commit grep
> (`scripts/check-license-headers.sh`, `.github/workflows/license-headers.yml`). No
> `REUSE.toml`, no `LICENSES/` directory. FlorisBoard-derived files still carry their
> Apache-2.0 SPDX headers; the Apache text lives at `third_party/Apache-2.0.txt`. The
> original REUSE-based prompt is kept below for reference only.

```
Make the repo REUSE-compliant (https://reuse.software) so every file carries SPDX copyright + license
info and CI enforces it. The project is open-core: most files are GPL-3.0-or-later, but files
ported/adapted from FlorisBoard are Apache-2.0. Use the `reuse` CLI (install via `pipx install reuse`).

1. Download license texts into a top-level LICENSES/ directory:
     reuse download GPL-3.0-or-later Apache-2.0
   Keep the existing root LICENSE (GPLv3) and LICENSE-third-party files too — F-Droid/GitHub display
   those; reuse only requires the LICENSES/ copies.

2. Annotate the maintainer's own source files as GPL (do this per-module, recursively, but EXCLUDE the
   FlorisBoard-derived files in step 3):
     reuse annotate --recursive --skip-unrecognised \
       --copyright "PJB.ee" --year 2026 --license GPL-3.0-or-later <module/src dirs>
   Resulting header per file:
     // SPDX-FileCopyrightText: 2026 PJB.ee
     // SPDX-License-Identifier: GPL-3.0-or-later

3. Annotate ONLY the FlorisBoard-derived files (the lifecycle service, EditorInstance image-commit
   logic, AppInputFeedbackController, ImeRootView) as Apache-2.0 with dual copyright:
     reuse annotate --merge-copyrights \
       --copyright "2022-2025 The FlorisBoard Contributors" \
       --copyright "2026 PJB.ee" \
       --license Apache-2.0 <file>
   For near-verbatim copies, retain the original Apache header instead.

4. For non-text assets (icons, PNG/WebP, XML resources where a header is impractical), add a root
   REUSE.toml with bulk annotations rather than editing each file, e.g.:
     version = 1
     [[annotations]]
     path = ["app/src/main/res/**", "**/*.png", "**/*.webp"]
     SPDX-FileCopyrightText = "2026 PJB.ee"
     SPDX-License-Identifier = "GPL-3.0-or-later"
   (App name/icon remain Reactum branding — they are still copyright-noted but are NOT a grant of
   trademark rights.)

5. Verify locally until clean:
     reuse lint   # must exit 0

6. Add CI enforcement at .github/workflows/reuse.yml:
     name: REUSE Compliance
     on: [push, pull_request]
     jobs:
       reuse:
         runs-on: ubuntu-latest
         steps:
           - uses: actions/checkout@v4
           - uses: fsfe/reuse-action@v5

Optional: add the official reuse pre-commit hook. Do not alter application logic — headers/metadata only.
```
