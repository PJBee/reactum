# Reactum — Implementation Plan

> Historical document — `:picker-ui` was dissolved into `:keyboard-ui`/`:app` in the 2026-12 UI rewrite; module references below are pre-dissolution.

Android keyboard (IME) that replaces letter keys with a scrollable grid of user-curated images; picking an image inserts it into the target app. A companion app manages the library. This plan encodes all user-confirmed decisions from research (`planning/research.md`). Repo license: **GPLv3**.

---

## 1. Overview & Architecture

Reactum = thin keyboard surface over a growable image library. `:app` owns all data (Room DB + image files in its private storage) and exposes them over a signature-permission-guarded ContentProvider. `:keyboard` is a provider client: it caches the current grid in memory and never reads image bytes until a commit/paste. The app also embeds a preview of the real keyboard panel via the shared `:picker-ui` module (§9).

**Release shape (user decision, 2026-12-25): ONE installable APK / ONE package (`app.pjb.reactum`).** The user must never install two apps. `:keyboard` is an Android *library* whose manifest (IME service + method meta) merges into the `:app` APK; the app and IME share one UID and one signing cert, so the signature permission between them degrades to an internal seam (§4). Final IME id: `app.pjb.reactum/.keyboard.ReactumKeyboardService` (platform-normalized form of the merged FQCN `app.pjb.reactum.keyboard.ReactumKeyboardService`).

```mermaid
graph LR
  subgraph keyboard process
    IME[":keyboard<br/>ComposeView IME"]
  end
  subgraph app process
    APP[":app<br/>library UI"]
    DB[("Room DB<br/>metadata + tags")]
    FS[("private storage<br/>image files")]
    CP["ContentProvider<br/>sig-perm guarded<br/>grantUriPermissions"]
    APP --> DB
    APP --> FS
    CP --> DB
    CP --> FS
  end
  subgraph core
    CORE[":core<br/>pure JVM<br/>ImageSource contract + models"]
  end
  PICKER[":picker-ui<br/>shared chips + grid panel<br/>Compose Android library"]
  IME -->|query metadata / image URIs| CP
  IME -->|commitContent / clipboard| TARGET[Target app field]
  IME --> PICKER
  APP --> PICKER
  PICKER --> CORE
  IME -.->|same signing key<br/>signature permission| CP
```

Data flow: user taps image in IME → IME resolves `imageId → content URI` via the provider → `InputConnectionCompat.commitContent(..., INPUT_CONTENT_GRANT_READ_URI_PERMISSION)` (primary) or clipboard copy + paste prompt (fallback).

---

## 2. Module Layout & Dependency DAG

One Gradle repo, four modules:

| Module | Type | Contents | Depends on |
|---|---|---|---|
| `:core` | **pure JVM** (Kotlin/JVM) | `ImageSource` plug-in contract, metadata models (`ImageMeta`, `SourceQuery`, tag/filter value objects). **MUST NOT import `android.*`.** | nothing (kotlinx-coroutines only) |
| `:picker-ui` | Android library (Compose) | shared tag-chips + image-grid panel composables — the keyboard panel, consumed by `:keyboard` and rendered by `:app`'s preview (§9) | `:core` |
| `:keyboard` | Android **library** (IME; merged into the single `:app` APK) | `InputMethodService`, `ComposeView` hosting the `:picker-ui` panel, provider client, in-memory grid cache, insertion logic | `:picker-ui` (→ `:core`) |
| `:app` | Android app (companion; the single installable APK) | library management UI, Room DB, image files, ContentProvider, imports, Settings, preview panel; depends on `:keyboard` so the IME ships in the same APK | `:picker-ui` (→ `:core`), `:keyboard` |

```mermaid
graph TD
  keyboard --> pickerui
  app --> pickerui
  pickerui --> core
```

Note (Phase 4, §15): `:picker-ui` has been dissolved — `:keyboard` and `:app` each host their own grid surface; the table and diagram above describe the pre-rewrite architecture.

Why `:core` is pure JVM:
- The plug-in contract and models must stay Android-free so any image source (local provider today; Tenor/Giphy/Unsplash later) can be implemented, tested, and unit-tested on the JVM without Android dependencies (HoneyBoard precedent, research §1.1/§1.2).
- Keeps both apps free of contract drift: one definition, two thin adapters.
- Enables fast pure-JVM unit tests of contract behavior (see §11).

---

## 3. `ImageSource` Contract (`:core`)

Pseudo-code signatures only — no compiled code in this plan.

```kotlin
// :core — pure JVM. No Uri, no android.*, no Context.
interface ImageSource {
    /** Opaque, stable, unique string ID. Never parsed for platform meaning. */
    val sourceId: String

    /** List images matching a platform-neutral query. */
    suspend fun query(q: SourceQuery): List<ImageMeta>

    /** Resolve a source-local reference to displayable bytes (platform adapter maps it to a Uri later). */
    suspend fun resolve(refId: String): ImagePayload?
}

data class SourceQuery(
    val tags: List<String> = emptyList(),   // AND semantics; v1 UI filters by a SINGLE active tag (multi-tag deferred → IDEAS.md)
    val nameContains: String? = null,       // search
    val limit: Int = 200,
)

data class ImageMeta(
    val refId: String,          // opaque; maps to provider row id / image id
    val sourceId: String,
    val name: String,
    val mimeType: String,       // e.g. "image/png", "image/gif", animated "image/webp" — animation INCLUDED in v1
    val tags: List<String>,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
)

data class ImagePayload(val refId: String, val mimeType: String)
```

Adapter mapping (per app, thin, in Android layer):
- `:app` — `LocalLibrarySource`: `sourceId = "local"`, `refId` = Room `images.id`; maps `ImageMeta` → content URI `content://<authority>/images/<id>/file` from the private provider.
- `:keyboard` — client-side mapping only: `refId → content URI` string; no decoding logic.

Future remote source (Tenor/Giphy) note: implement `ImageSource` with `sourceId = "tenor"`, `refId` = API id; the Android adapter maps `refId` to a downloaded-cache `Uri` (file in app cache dir) after fetch. Nothing in `:core` or the keyboard changes — the keyboard renders whatever `query()` returns and inserts whatever URI the adapter resolves. A source registry (list of `ImageSource` implementations, selected by tag chip or settings) is the only extension point needed later.

---

## 4. ContentProvider Contract (`:app` owns; `:keyboard` client)

- **Authority**: `com.reactum.library` (placeholder finalized at scaffold time).
- **Permission**: custom signature-level permission `com.reactum.permission.ACCESS_LIBRARY` (`android:protectionLevel="signature"`); provider declared `android:permission` = that permission, `android:exported="true"` (keyboard must reach it cross-process), with `android:grantUriPermissions="true"`.
- **Guard degradation (single-APK decision)**: with `:keyboard` merged into the `:app` APK, IME and provider share one package/UID/cert — the signature permission is trivially satisfied and the cross-process/signing-key hazard is gone. The permission definition + usage are KEPT (not removed) as the documented internal seam; the ContentProvider remains the architecture boundary between IME code and data layer. `:app` owns the only signing config.
- **URI surfaces**:
  - `content://com.reactum.library/images` — metadata query (projection: id, name, mimeType, tags via join, position). Cursor batching required for large libraries.
  - `content://com.reactum.library/images/<id>` — single metadata row.
  - `content://com.reactum.library/images/<id>/file` — image bytes (open type = row's `mimeType`).
- **Grant semantics**: per-commit read grants via `INPUT_CONTENT_GRANT_READ_URI_PERMISSION` in `commitContent` (decision 5). The clipboard fallback carries the content URI in a `ClipData` item; the target app can only read it if it holds a grant — see §7 for the fallback UX consequence.

---

## 5. Room Schema Sketch (`:app`)

```
images
  id          INTEGER PRIMARY KEY AUTOINCREMENT
  name        TEXT NOT NULL            -- editable display name; NOT unique (names may repeat)
  relPath     TEXT NOT NULL            -- relative path inside private storage (filesDir/images/…)
  mimeType    TEXT NOT NULL
  widthPx     INTEGER
  heightPx    INTEGER
  sizeBytes   INTEGER
  position    INTEGER NOT NULL         -- drag order; globally unique, gap-free after reorder
  createdAt   INTEGER NOT NULL
  updatedAt   INTEGER NOT NULL

tags
  id          INTEGER PRIMARY KEY AUTOINCREMENT
  name        TEXT NOT NULL UNIQUE   -- flat tags; no hierarchy/colors

image_tags
  imageId     INTEGER NOT NULL → images.id
  tagId       INTEGER NOT NULL → tags.id
  PRIMARY KEY (imageId, tagId)
```

Where sort order lives: `images.position` — the single source of truth for read-only ordering in the keyboard (decision 4). **ONE global drag order**: no per-tag ordering; tag views reuse the global order and the keyboard mirrors it read-only. Drag-reorder in `:app` persists a gap-free renumbering of `position` for the affected range. Import appends with `position = max(position)+1`. Tag filter does not reorder; it selects a subset rendered in `position` order.

---

## 6. Keyboard UI Spec (`:picker-ui` panel, consumed by `:keyboard`)

Panel composables (tag-chip row + image grid) live in `:picker-ui` — shared with the app's preview (§9); `:keyboard` consumes them inside its `ComposeView`.

Layout (top → bottom):

1. **Tag-chip filter row** — horizontally scrollable `FilterChip`s, one per tag from the provider (cached); tapping toggles a local filter over the in-memory grid metadata; "All" chip clears.
2. **Image grid** — `LazyVerticalGrid` with Coil (`coil-compose` 3.7.0) memory+disk caching; **read-only order = the app's drag order** (`position` ASC); no pre-rasterized sprite pages in v1. Animated GIF/WebP render natively via the platform `ImageDecoder` on API 31+ (minSDK 31) — no extra decoder artifact.
3. **Action row** — backspace button (`InputConnection.deleteSurroundingText`), "open companion app" shortcut (explicit intent to `:app` main activity), "previous keyboard" shortcut (`supportsSwitchingToNextInputMethod="true"` in `method.xml` + `switchToNextInputMethod(false)`).
4. **Empty state** — message + "Open app" shortcut (the companion-app shortcut above).

Animation performance guardrails (v1 scope):
- `LazyVerticalGrid` composes only visible cells → animation cost is bounded to on-screen items.
- Cap Coil memory cache (size-bounded); the IME lean path never preloads animation frames beyond visible cells.
- Off-screen prefetch: consider static first-frame thumbnails to keep scroll cheap.

Disabled-state rules (hostile inputTypes):
- `inputType` ∈ {`TYPE_TEXT_VARIATION_PASSWORD`/`TYPE_WEB_PASSWORD`, `TYPE_NUMBER`, `TYPE_NUMBER_VARIATION_PASSWORD`, `TYPE_PHONE`} → grid rendered **disabled** (grayed, non-tappable) with a message ("Images can't be inserted here"); **never attempt insertion**.
- Fields declaring `contentMimeTypes` without image types → grid disabled with same message.
- Otherwise enabled; insertion path decided per-tap at commit time (§7).

Future note — subtypes: `method.xml` `<subtype>` entries could expose "image mode" vs "text mode" (research §1.4); v1 ships a single subtype.

---

## 7. Insertion + Fallback Flow (exact APIs, decision 5)

Primary path (Commit Content):
1. `onStartInputView(EditorInfo, restarting)`: read `EditorInfoCompat.getContentMimeTypes(inputEditorInfo)`.
2. If non-empty and `ClipDescription.compareMimeTypes("image/*", types) > 0` → field accepts images; enable taps.
3. On image tap: `InputConnectionCompat.commitContent(currentInputConnection, editorInfo, InputContentInfoCompat(uri, ClipDescription(name, arrayOf(mimeType)), null), INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`; `uri` = `content://com.reactum.library/images/<id>/file` resolved via the provider.
4. `commitContent` returns `false` (field stopped accepting mid-session) → fall through to fallback.

Fallback path (common case — most fields declare nothing, research §1.3):
5. Copy the image to the clipboard as a `ClipData` item carrying the content URI (`ClipData.newUri`) via `ClipboardManager.setPrimaryClip`.
6. Show a lightweight, non-modal prompt on the keyboard: "Image copied — long-press the field and tap Paste." The target app reads the URI only if it holds a read grant, so paste success is app-dependent; many apps paste text only (research §1.3, risk R2).
7. If the clipboard write is rejected (e.g. secure fields) → message: "This field doesn't accept images."

Sequence sketch:

```
User taps image ──► keyboard: mime check (from onStartInputView cache)
  ├─ accepts image ──► commitContent(uri, GRANT_READ) ──► done
  └─ unknown/rejects ──► clipboard + prompt ──► user pastes ──► done (app-dependent)
```

---

## 8. Cold-Start / Performance (decision 6 + research §1.5)

- `onCreateInputView()` returns a **cheap synchronous initial view**: a `ComposeView` hosting a skeleton (chips placeholder + grid placeholder). No DB/provider work on this path.
- **Lazy load on first panel show**: provider metadata query + Coil warm on first `onStartInputView`/first show; subsequent invocations reuse the in-memory grid cache.
- **Cache views** for subsequent invocations (official guidance: "Cache resources and views for subsequent invocations").
- **Release on hide**: in `onFinishInputView`/`onHideInputView` evict bitmap caches (Coil `ImageLoader` memory cache clear/trim) and drop the grid payload; use a delayed message to release if hidden for a few seconds (official IME guidance, research §1.4).
- Compose runtime cost on first frame is accepted (FlorisBoard precedent); the lean path above is the mitigation. Pre-rasterized sprite pages explicitly **out of scope for v1** (decision 4).
- Grid image decode: Coil disk cache keyed by provider URI; thumbnails requested at grid cell size.

---

## 9. `:app` Feature Spec (companion app)

- **Navigation (settled)**: NO bottom nav. Library screen controls: top-bar action (a) gear → dedicated **Settings** screen ONLY; the preview control is a **bottom handle bar**; plus the FAB as the third control. **Bottom handle bar**: slim persistent strip (~24–32dp) at the bottom of the Library screen — grab handle + keyboard icon + "Preview keyboard" label; tap = expand the preview panel to keyboard height; drag down / chevron / Back = collapse; expanded/collapsed state persists in DataStore; collapsed = full-height library. Rationale (updated): M3 guidance — no bottom navigation bar for fewer than three destinations; the "nav bar permanently obstructed" concern no longer applies because the handle bar sits ON the panel's own strip (spatial coupling) — there is still no bottom nav; Fossify-style top-bar actions → Settings matches the 2-destination IA.
- **FAB**: extended FAB labeled "Import" — the Library screen's primary action; triggers the same photo-picker pipeline as the empty-state import button. No FAB action for tag creation (tags are managed on-the-fly in the edit sheet and tag manager); no FAB menu/speed-dial in v1.
- **Settings screen**: theme (system/light/dark), share-in mode (quick/review), about/version. The preview drawer (same `PreviewSheet` as Library, same persisted `previewExpanded` state) is ALSO hosted on Settings (2026-12-27): the settings controls (theme, Material You, grid columns, keyboard size) drive the open preview live, so changes are visible as they are made. The bottom handle bar remains the Library's preview control; state persists in DataStore and is shared across both screens.
- **Preview panel**: trigger = the bottom handle bar (not a top-bar toggle); renders the actual keyboard UI via `:picker-ui` (not a mockup), fed by real library data through the same source path (`LocalLibrarySource` → provider); expanded/collapsed state persists in DataStore. Back behavior: the Back gesture/predictive-back animation (default in Compose, mandatory for SDK 36+ targets) closes the preview panel (and any open sheet) BEFORE exiting the Library screen — panel/sheet are overlays with their own back handling (Morphe-manager precedent). Landscape: if panel + library get cramped on expand, the panel may collapse to a toggle-only state; the handle bar stays reachable in landscape.
- **Import — photo picker**: `ACTION_PICK_IMAGES` (multiple selection); accepted formats = JPEG, PNG, WebP (static AND animated), GIF (static AND animated), HEIC; videos rejected (picker MIME filter `image/*` excludes videos by semantics). Original bytes **copied into private storage** (`filesDir/images/…`) and stored as-is — GIF/animated-WebP are self-contained, no transcoding; source file never touched.
- **Import — share-receive**: intent filter `SEND` + `image/*` (same filter — videos excluded); mode is a **setting on the Settings screen**: **quick** (DEFAULT — import immediately, date-based name, no tags, no dialog) or **review** (import dialog to set name/tags BEFORE import). Same copy-into-storage pipeline, bytes as-is.
- **No dedupe in v1**: names need not be unique (only `tags.name` is UNIQUE); dedupe deferred to `IDEAS.md`.
- **Naming**: optional display name; default = original filename (share-in quick mode: date-based); editable from the edit sheet.
- **Edit surface**: tap image → **bottom sheet** (rename, tag toggles, delete). No full-screen editor in v1.
- **Tags**: flat, user-created, many-to-many; created on-the-fly while editing; tag manager for global rename/delete; no hierarchy/colors.
- **Bulk actions v1**: multi-select limited to **DELETE** only; bulk-tagging/move deferred to `IDEAS.md`.
- **Drag-reorder**: `sh.calvin.reorderable` 3.1.0; ONE global order (`position`), no per-tag ordering; tag views reuse the global order; keyboard mirrors it read-only (see §5).
- **Search/filter**: free-text name search + SINGLE active tag filter; chip row mirrors the keyboard exactly (§6); multi-tag AND/OR deferred to `IDEAS.md`.
- **Storage**: original bytes copied to private storage; Coil downsamples for display; **no size cap in v1** (noted); delete = DB record + copied file; source file never touched.
- **Private-storage durability rationale**: picker URIs are transient grants and source media can be deleted/moved by the user; copying into app-private storage makes the library immune to source deletion and avoids re-permission flows. Private storage also needs no runtime permission.
- **Empty state**: hero copy only; importing lives solely in the persistent Import FAB (user decision 2026-12-27 — the hero's "Import images" button was dropped as redundant with the FAB). Enable/disable is the inline banner's job (guide §7 persistent state; deduped 2026-12-25 — the hero's second "Enable Reactum" CTA was removed as redundant with the banner).
- **Owner of everything**: `:app` owns the Room DB and image files (decision 2); the keyboard never writes.

---

## 10. Theming (decision 8)

- Material You **dynamic color** via Material 3 `dynamicColorScheme()` — native at minSDK 31 (no fallback path needed).
- Light / Dark / System theme setting on the Settings screen (§9), persisted via DataStore Preferences 1.3.0.
- Accent color selection deferred (future polish; Morphe has it, research §2.1).

---

## 11. Testing Strategy

| Layer | Scope | Kind |
|---|---|---|
| `:core` | `ImageSource` contract invariants, query/model semantics (pure JVM, no Android) | JUnit unit tests |
| Provider | Query projections, cursor batching, single-row fetch, file URI open, **permission enforcement** (unsigned/ungranted client denied) | Instrumented contract tests |
| IME | Service binds, `onCreateInputView` returns a view cheaply, `onStartInputView` mime classification (accepts/rejects/hostile inputTypes), `commitContent` happy path against a test field | Instrumentation smoke tests |
| Keyboard UI | Tag-chip filter behavior, grid order = provider order, disabled-state rendering for hostile inputTypes, animated cells bounded to visible cells | Compose UI tests |
| `:picker-ui` | Shared chips + grid panel rendering; preview panel fed by real library data | Compose UI tests |
| App UI | Import copy-into-storage (quick/review modes), FAB opens picker, edit sheet (rename/tag/delete), tag CRUD, reorder persistence, search/filter, bulk delete, Settings; handle bar expands/collapses preview on Library AND Settings (shared persisted state, live updates from settings controls); no preview control in top bar | Compose UI tests + Room test DB |

---

## 12. Phased Implementation Order

| Phase | Scope | Exit criteria (verifiable) |
|---|---|---|
| 1 | Scaffold: Gradle repo, `:core`/`:picker-ui`/`:keyboard`/`:app` modules, DAG wired, version catalog with pinned stack (§13), shared signing key config | `./gradlew build` green; `:core` compiles as pure JVM; `:picker-ui` wired into the DAG and compiles; `:keyboard`/`:app` signed with the same key (signature permission declared and resolvable) |
| 2 | `:core` contract + Room schema + DB in `:app` | `:core` unit tests pass on JVM; Room schema v1 exports; DB tests pass |
| 3 | `:app` import (picker + share-receive with quick/review modes), library grid UI, edit sheet, naming, tagging, tag manager, drag-reorder, search/filter, Settings screen, preview panel + handle bar, bulk delete | Import a photo → appears in library; reorder persists across app restart; tag filter works; Settings persists (theme/share-in mode); handle bar expands the preview panel rendering the real UI with library data; collapsed state persists; bulk delete removes DB records + copied files |
| 4 | ContentProvider (metadata + image URIs, sig permission, grantUriPermissions) | Contract tests pass; keyboard-side probe app queries metadata successfully; ungranted client denied |
| 5 | Keyboard: `ComposeView` IME, grid rendering, insertion primary + clipboard fallback, hostile-inputType disabling, previous-keyboard + app shortcuts | Smoke test: image inserted into a `contentMimeTypes`-accepting field via `commitContent`; fallback prompt shown for plain fields; password field shows disabled grid |
| 6 | Polish: Material You theming, cold-start optimizations (lazy load, cache views, evict on hide), onboarding | Cold-start path measured (first frame without provider/DB wait); hide-eviction verified; theming light/dark/system works |

---

## 13. Stack Pins (from Morphe's verified `libs.versions.toml`, research §2.1)

| Concern | Pin | Notes |
|---|---|---|
| Kotlin | **2.4.21** | Keep Morphe's verified pin — it is the tested combination for this stack; no boring-stable downgrade justified |
| Compose BOM | 2026.12.00 | Material 3 included |
| Koin | 4.2.2 | DI in both apps |
| Room | 2.8.5 | `:app` DB |
| coil-compose | 3.7.0 | Grid image loading/caching; animated GIF/WebP via `coil-gif` `AnimatedImageDecoder` on API 28+ (minSdk 31); shared loader in `keyboard-ui` with `allowRgb565(false)` (RGB_565 dither fix, commit `1a474b9`). |
| sh.calvin.reorderable | 3.1.0 | Drag-reorder |
| Navigation Compose | 2.10.2 | `:app` navigation |
| DataStore Preferences | 1.3.0 | Prefs (theme, filters) |
| kotlinx-coroutines | (BOM/verified version) | `:core` suspend contract |
| KSP | matches Kotlin 2.4.21 | Room + Koin processors |
| minSDK | **31** | Material You dynamic color is native; `ACTION_PICK_IMAGES` available |

**Excluded from v1** (future/optional): Ktor (no network in v1), Haze (blur polish), Firebase (any analytics/messaging). Listed as future/optional only.

**Licensing note**: Morphe is GPL-3.0 **plus §7 branding terms** (research §2.3). Reactum copies the **stack** (Compose, M3, Coil, Room, Koin, reorderable, Navigation, DataStore — all Apache/MIT/BSD, freely reusable); it must **never copy Morphe source code**. Reactum itself is GPL-3.0 (repo `LICENSE`).

---

## 14. Open Risks

| # | Risk | Mitigation |
|---|---|---|
| R1 | Cross-process provider latency on cold start (first query per IME session) | Lean-path design (§8): cheap initial view, lazy load, in-memory grid cache, Coil disk cache |
| R2 | Many target apps paste text only from the clipboard | Prompt UX sets expectation (§7 step 6); primary path (Commit Content) is the reliable one where fields opt in |
| R3 | Animated cells in grid/IME cost decode + CPU | Visible-cell bounding (LazyGrid), Coil memory-cache caps, first-frame-only prefetch; target-app acceptance still governed by field `contentMimeTypes` — `image/*` fields accept gif; strict jpeg/png-only fields fall back to clipboard like any image |
| R4 | `commitContent` failures mid-session (field changed acceptance) | Return-value check → clipboard fallback (§7 step 4) |
| R5 | ~~Signing-key mismatch between `:app` and `:keyboard`~~ — moot since the single-APK decision: one APK, one cert, permission trivially satisfied (§4 guard degradation) | Resolved by module merge; `:app` owns the only signing config |
| R6 | Large libraries → slow provider queries | Cursor batching, `limit` in `SourceQuery`, tag-filtered queries instead of full-table scans |
| R7 | Preview panel consumes keyboard-height space on small screens (Library screen) | Fixed bottom panel with constrained height; library list scrolls above it; minor layout risk only |

---

## 15. UI Rewrite Phases (branch `ui-rewrite`)

Full rebuild of every UI surface against `docs/ui-design.md` (M3 Expressive); `:picker-ui` dissolves — `:keyboard` gets its own expressive IME grid surface, `:app` its own library grid, shared logic stays in `:core`. Data/provider/tests-data untouched; UI tests rewritten per screen in the same commit. Detail + per-screen contracts: `planning/ui-rewrite-plan.md`. Gate: per-phase screenshots approved by the user before the next phase; merge to `main` when all phases green.

| Phase | Scope | Status |
|---|---|---|
| 1 | Library + nav: LibraryScreen rewrite (tinted shell, AlertDialog bulk-delete, selection badges), app-local `ui/components` TagChipRow/SkeletonGrid | [ ] |
| 2 | Onboarding/import/preview/tags/edit-sheet: strings + expressive CTAs, chip-based import dialog + theme fix, app-local preview grid + 48dp handle bar, tag manager grouped-list rebuild, edit-sheet pass | [ ] |
| 3 | Settings rebuilt from scratch (behavior contracts only: testTags, persistence, dialog flow, IME state, seeder, About); prior Photos geometry is input, not constraint | [ ] |
| 4 | Keyboard expressive IME grid surface (local chips/grid/skeleton, KeyboardPanelTest) + `:picker-ui` module dissolution (§2/§6/§9 picker-ui references above are superseded) | [ ] |