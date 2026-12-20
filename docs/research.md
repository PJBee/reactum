# Reactum Research Report — Modern Android IMEs & the "Morphe" App

*Research date: 2026-12-20. Confirmed facts are cited; inferences are marked.*

---

## PART 1 — Modern Android Keyboard (IME) Implementations

### 1.1 The most recently active open-source Android keyboards

Ranked by observed activity (release dates / repo push dates verified via search and repo reads):

| Keyboard | License | Stack | Activity evidence |
|---|---|---|---|
| **FlorisBoard** ([github.com/florisboard/florisboard](https://github.com/florisboard/florisboard)) | Apache-2.0 (confirmed via GitHub API) | **Kotlin, built entirely on Jetpack Compose** (per official docs: "FlorisBoard is built entirely with Jetpack Compose") | Repo pushed 2026-12-20 (today), 8.8k stars; v0.6.0-alpha02 released Jan 2026; active 2025 Year-in-Review discussion |
| **Expressive-Keyboard** ([github.com/kotlalipopus/Expressive-Keyboard](https://github.com/kotlalipopus/Expressive-Keyboard)) | MIT | **Kotlin + Jetpack Compose + Material 3 Expressive** (`material3` 1.5.0-alpha13, `MaterialExpressiveTheme`, expressive motion scheme) | Repo updated ~1 month ago; 362 stars |
| **AnySoftKeyboard** ([github.com/AnySoftKeyboard/AnySoftKeyboard](https://github.com/AnySoftKeyboard/AnySoftKeyboard)) | Apache-2.0 | Java (historically), Android Views, XML-defined keys | v1.13-r2 released 2026-09-08; 3.4k stars |
| **HeliBoard** ([github.com/HeliBorg/HeliBoard](https://github.com/HeliBorg/HeliBoard)) | GPL-3.0-only | **Java**, AOSP/OpenBoard fork, Android Views + XML keyboard layouts (no Compose — confirmed by `helium314/keyboard/keyboard/*.java` paths and `res/xml/kbd_*.xml` layouts) | v4.3-beta2 released Nov 2025; v3.6 Nov 2025; most-installed FOSS keyboard per third-party reviews |
| **HoneyBoard** ([codeberg.org/propagandalf/HoneyBoard](https://codeberg.org/propagandalf/HoneyBoard)) | Unlicense (public domain) | **Kotlin 100% + Jetpack Compose**, "hexagonal" architecture: 15 Gradle modules, pure-JVM core that cannot import `android.*`, Material Expressive, DataStore prefs | Last commit 2026-05-31 |

Gboard itself is closed-source; the official Android docs name it as the reference implementation of the Commit Content API ([image-keyboard docs](https://developer.android.com/develop/ui/views/touch-and-input/image-keyboard)). A curated ecosystem list exists at [ideas-no996/awesome-android-keyboards](https://github.com/ideas-no996/awesome-android-keyboards).

### 1.2 What we can learn per keyboard

**FlorisBoard** — the closest architectural precedent for Reactum's "thin keyboard over a growable library":
- UI: fully Jetpack Compose, wrapped into the IME via a `ComposeView` inside `onCreateInputView()` (the docs' [Custom UI Components & KeyboardView](https://bramburn.github.io/florisboard/docs/technical/custom-ui) page; same embedding pattern is described in the community [Android Keyboard Design Guide](https://made-in-jurgistan.github.io/android-keyboard-design-guide) §7.2 — `onCreateInputView()` must return a `View`, so a Compose screen goes inside a `ComposeView`).
- Candidate/media UI: panels are Compose composables driven by an `imeController.activeState` state flow (see `ime/media/emoji/EmojiPaletteView.kt` — collects editor info and renders an emoji palette from it).
- Theming: its own design-token/theme system ("Snygg" rules, `FlorisImeUi.kt`), i.e., a generated theme layer rather than raw Material defaults.
- Insertion: emoji are Unicode text committed via `InputConnection.commitText()` (standard path). No image insertion — *inference: FlorisBoard does not use Commit Content; its media panels are text-producing.*

**Expressive-Keyboard** — the most relevant modern reference for Reactum's non-text panels:
- Kotlin + Compose + **Material 3 Expressive** components; theming includes "Material You colors, themes and skins, custom fonts, gallery photo behind the keys."
- Has a **GIF panel** backed by the **Giphy API** (internet permission explicitly for "GIFs (Giphy)") — i.e., it fetches GIFs from a remote provider, which is exactly Reactum's future plug-in-source shape (local library today, Tenor/Giphy later). A built-in GIF set is used without an API key.
- Plugin/mod system: custom buttons, themes, and JavaScript (QuickJS) that can "draw and animate over the keyboard, press keys and change layouts on the fly" — a precedent for the plug-in contract idea, though JS-scripting is heavier than Reactum needs.
- Emoji rendered from bundled webp sprite sheets (Twemoji/Noto/Blob/OpenMoji styles in `assets/emoji/*/0.webp…` with index files) — a lean technique: pre-rasterized emoji pages instead of font rendering.
- First-run setup screen (theme pick, feature toggles) — matches Reactum's lean-keyboard onboarding.

**HeliBoard / AnySoftKeyboard** — the Java/Views generation: XML-defined keyboards, custom `KeyboardView`, popup panels (emoji/clipboard) as Views. Still the most-installed FOSS keyboards, useful for battle-tested input-connection handling and subtype switching, but not for UI architecture. HeliBoard's emoji insertion is via Unicode text (`EmojiViewCallback.java` in the Views-based codebase). *Inference from repo structure: neither uses Compose.*

**HoneyBoard** — worth studying for architecture discipline: modular Gradle project with an enforced dependency DAG, a **pure-JVM core that cannot import `android.*`** (perfect template for Reactum's "image source plug-in contract" living outside Android), DataStore prefs, and CLDR-data-driven layouts. Min SDK 34.

### 1.3 Non-text insertion: the Commit Content API (critical for Reactum)

Android has an **official, universal image-insertion path** since Android 7.1 (API 25) — the Commit Content API ([official docs](https://developer.android.com/develop/ui/views/touch-and-input/image-keyboard)):

1. The focused editor declares accepted MIME types in `EditorInfo.contentMimeTypes` (via `EditorInfoCompat.setContentMimeTypes` / `OnReceiveContentListener`).
2. The IME reads the list in `onStartInputView()` using `EditorInfoCompat.getContentMimeTypes()` + `ClipDescription.compareMimeTypes()` and shows only content the field accepts.
3. The IME commits rich content with `InputConnectionCompat.commitContent(currentInputConnection, editorInfo, InputContentInfoCompat(uri, ClipDescription(desc, mimeTypes), linkUri), INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`. The URI comes from a **ContentProvider**; the docs recommend a non-exported provider with `grantUriPermissions=true`.
4. Semantics: rich content is committed **immediately** (not cursor-editable like text), can ignore cursor position, and `commitContent()` returns false if the field doesn't accept the type (a real-world failure report: [anomalyco/rune#6148](https://github.com/anomalyco/rune/issues/6148) — images dropped because the field set no `contentMimeTypes`).
5. **Apps rarely opt in**: plain `EditText` fields have `contentMimeTypes == null`, so image insertion only works in fields that explicitly accept it (Google Messages etc. per the docs; older articles: [danlew.net](https://blog.danlew.net/2019/03/25/preventing-unwanted-content-from-google-keyboard), [buffer.com](https://buffer.com/resources/exploring-image-keyboard-support-on-android/)). Flutter's `TextField` added `insertContent` support only recently ([Flutter breaking change note](https://docs.flutter.dev/release/breaking-changes/insert-content-text-input-client)).

**Implication for Reactum:** the planned design (standard insertion when accepted, clipboard fallback with prompt) matches platform reality exactly. Confirmed mechanics:
- **Primary path:** check `contentMimeTypes` in `onStartInputView`; if the field accepts `image/*`, serve images from a private, non-exported ContentProvider (`grantUriPermissions`) and call `commitContent` with `INPUT_CONTENT_GRANT_READ_URI_PERMISSION`.
- **Fallback path:** clipboard. Precedent: the 2015-era emoji keyboards used "share intents, a ContentProvider and the clipboard" ([anthonywentzel.com](https://www.anthonywentzel.com/blog/android-keyboard-send-images)); the official docs describe clipboard/share as the historical workarounds. Note clipboard can only carry *text* reliably via `InputConnection.commitText`-adjacent paste simulation; an image on the clipboard requires the *user* to paste (hence the prompt — consistent with Reactum's plan). *Inference: committing a file URI to the clipboard + prompting the user to paste is the pragmatic fallback; some apps paste images, most paste text only.*
- **Emoji caveat:** if Reactum ever emits emoji as characters, those go through plain `commitText` and work in every field — only raster images/stickers need Commit Content.

### 1.4 Android IME API specifics worth knowing

From the official [Create an input method](https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method) doc (re-read in full):

- **Service declaration:** `InputMethodService` subclass with `android:permission="android.permission.BIND_INPUT_METHOD"`, intent filter `android.view.InputMethod`, and metadata `android.view.im` → `res/xml/method.xml`. Only one IME active at a time; user enables via Settings.
- **Lifecycle / UI:** `onCreateInputView()` returns the input `View` (Compose goes inside a `ComposeView`); `onCreateCandidatesView()` for suggestions (optional, default null); `onStartInputView(EditorInfo, restarting)` receives the target field's `EditorInfo` (`inputType`, `contentMimeTypes`, private IME options).
- **Text insertion:** `getCurrentInputConnection()` → `commitText`, `setComposingText`, `deleteSurroundingText`, `getTextBefore/AfterCursor`; raw `KeyEvent`s possible. Don't call `commitContent` while composing text (focus loss).
- **Subtypes & switching:** `<subtype>` entries in `method.xml` expose modes/languages; `supportsSwitchingToNextInputMethod="true"` + `switchToNextInputMethod(false)` enables the "previous keyboard" shortcut — **directly relevant to Reactum's previous-keyboard button**. Subtype choice also matters if Reactum later exposes "image mode" vs "text mode" as a subtype.
- **Performance guidance (official doc, near-verbatim):** "Bring up the IME's UI quickly. Preload or load on demand any large resources… Cache resources and views for subsequent invocations… Release large memory allocations immediately after the input method window is hidden, so that applications have sufficient memory to run. Use a delayed message to release resources if the IME is hidden for a few seconds." *This is the documented basis for Reactum's lean cold-start path: inflate a minimal view synchronously in `onCreateInputView`, load the image grid/DB lazily, and evict bitmaps on hide.*
- **UI constraints:** in non-fullscreen mode the IME should occupy no more than half the screen; handle landscape/portrait; detect `inputType` (e.g., disable the image grid for password/number fields — a field where image insertion is meaningless).
- **Process/memory:** the IME is a system-visible service in its own process; the docs above are the operative constraint (memory is "lent" from apps, release aggressively). *No hard documented per-IME memory cap found; the practical rule is the official "release on hide" guidance.*

### 1.5 Cold-start takeaways (synthesis)

- Compose-in-`ComposeView` is proven (FlorisBoard, HoneyBoard, Expressive-Keyboard) but pays a Compose runtime cost on first frame; the lean-path mitigation is the official guidance: cheap synchronous initial view, lazy grid loading, cached views.
- Pre-rasterized image pages (Expressive-Keyboard's webp sprite approach) avoid per-item decode at grid build time.
- A private ContentProvider + Room metadata DB keeps the IME process free of image bytes until commit; grant URI permission per commit.

---

## PART 2 — The Open-Source "Morphe" Android App

**Found and verified.** The name is exactly **"Morphe"**. It is an Android app that patches YouTube/YouTube Music/Reddit at the bytecode level (successor to ReVanced Manager), built by former ReVanced developers.

- **Main Android app:** [github.com/MorpheApp/morphe-manager](https://github.com/MorpheApp/morphe-manager) — 11.8k stars, Kotlin, **GPL-3.0**, actively developed (created 2025-11-26 per GitHub metadata).
- Sister repos: [morphe-patcher](https://github.com/MorpheApp/morphe-patcher) (patching library), [morphe-patches](https://github.com/MorpheApp/morphe-patches), [morphe-desktop](https://github.com/MorpheApp/morphe-desktop). Website: [morphe.software](https://morphe.software/).

### 2.1 Technology stack (confirmed from `gradle/libs.versions.toml`, main branch, read today)

| Concern | Choice | Version |
|---|---|---|
| Language | **Kotlin** | 2.4.21 |
| UI | **Jetpack Compose** (BOM-managed) + **Material 3** | compose-bom **2026.12.00** |
| DI | **Koin** (koin-android, koin-androidx-compose, koin-workmanager) | 4.2.2 |
| DB | **Room** (runtime/ktx/compiler; 20 exported schema versions incl. `app.morphe.manager.data.room.AppDatabase`) | 2.8.5 |
| Navigation | **Navigation Compose** | 2.10.2 |
| Image loading | **Coil** (`coil-compose` 2.7.0; `coil` and app-icon-loader 1.5.0) | — |
| Networking | **Ktor** (core, okhttp engine, kotlinx-serialization content negotiation) | 3.6.2 |
| Prefs | **DataStore Preferences** | 1.3.0 |
| Drag-reorder | **sh.calvin.reorderable** (`reorderable`) | 3.1.0 |
| Blur | **Haze** (`dev.chrisbanes.haze`, blur of content under floating chrome) | 2.2.0 |
| Icons | `com.composables` icons (Material Symbols rounded + filled CMP, Font Awesome brands) | 2.2.1 |
| Other notable | kotlinx-coroutines 1.11.0, kotlinx-serialization-json 1.13.0, kotlinx-collections-immutable, WorkManager 2.12.0, lifecycle 2.11.1, splashscreen 1.2.0, Firebase Messaging, Shizuku/LibSU/root tooling (domain-specific), KSP, ProGuard 7.10.0 | — |

Architecture: the repo carries Room schemas, AIDL services (patching runs in a separate process with configurable memory limit per the README), a fork lineage from ReVanced Manager/URV, and features that map closely to Reactum's companion-app needs: **app-list sorting/reordering, home-screen drag-rearrange, grouping, multi-select bulk actions, animated backgrounds, Material You themes with accent-color selection, Pure Black mode**. README confirms "System / Light / Dark / Material You themes" and "Accent color selection."

### 2.2 Libraries Reactum could adopt from Morphe's stack

Directly reusable for Reactum's companion app (and all are plain AndroidX/third-party libraries, not Morphe code):
- **Compose BOM + Material 3** — same foundation; Material You dynamic theming is first-class here.
- **Coil** — image grid loading/caching (essential for a photo/sticker grid).
- **Room** — the metadata+tags DB pattern (20 schema generations of real-world migration practice).
- **sh.calvin.reorderable** — drag-reorder for the companion app's tag/grid ordering.
- **Navigation Compose**, **Koin**, **DataStore**, **kotlinx-collections-immutable** — architecture kit.
- **Haze** — optional polish (blur under floating panels).

### 2.3 Licensing constraints on reuse

- **Morphe code is GPL-3.0** (confirmed on repo metadata and README) with **GPLv3 §7 additional terms**: derivative works must not use the "Morphe" name/branding (see [LICENSE](https://github.com/MorpheApp/morphe-manager/blob/main/LICENSE) and NOTICE). **Consequence: Reactum must not copy-paste Morphe source code** (that would make Reactum a GPL derivative and force GPL licensing + branding separation). **Using its library dependencies is entirely fine** — Compose, Material 3, Coil, Room, Koin, reorderable, Haze etc. are each under Apache-2.0/MIT/BSD licenses; the GPL constraint applies to Morphe's own code, not its dependency choices.
- Practical rule: **copy the stack, not the code.** Reading Morphe for patterns is fine; verbatim reuse is not.

### 2.4 Note on name disambiguation

"Morphe" is also the name of a French/Greek concept and there are unrelated "Morphe" brands (e.g., a cosmetics company), but the only open-source **Android app** named Morphe found is MorpheApp/morphe-manager (plus the patcher/patches/desktop siblings, which are Java/Kotlin tooling, not the Compose app). The Android app to study is **morphe-manager**.

---

## Bottom line for Reactum

1. **Insertion design is validated by the platform**: check `EditorInfo.contentMimeTypes` → `commitContent` via a private `grantUriPermissions` ContentProvider → clipboard fallback with prompt. Official docs confirm Gboard is the reference implementation; most fields won't accept images, so the fallback is the common case — plan the prompt UX accordingly.
2. **Architecture precedent**: FlorisBoard (Compose IME, Apache-2.0) + HoneyBoard (pure-JVM core, module DAG) prove the Compose-in-IME and contract-isolation patterns; Expressive-Keyboard (MIT) proves Giphy-style remote image sources and Material 3 Expressive/Material You theming in an IME today.
3. **Companion-app stack**: adopt Morphe's dependency stack (Compose BOM 2026.12, M3, Coil, Room, Koin, reorderable, Navigation Compose) — libraries are freely reusable; Morphe's GPL-3.0 + §7 branding terms only block copying its source code.
4. **Cold start**: follow the official IME guidance — minimal synchronous `onCreateInputView`, lazy grid/DB load, bitmap eviction on hide.