# Motion pass — audit report (Phase 1)

Date: 2026-12-30 · Branch: `motion-pass` · Scope: TODO item 4. Audit of every Compose surface in `:app`, `:keyboard-ui`, `:keyboard` against the repo motion rules (`docs/ui-design.md` §3, owner directive 2026-12-30) and M3 Expressive motion guidance. No code changes in this phase.

## Executive summary

The repo already has a strong, token-driven motion core: `MotionScheme.expressive()` at the theme, token specs on navigation transitions, the search-pill morph, the editor-sheet pop-in/info↔edit morph, the share-mode container morph, the theme reveal, drag-tile lift, and scroll edge fades — most with explicit reduced-motion handling. What remains is a set of **instant state changes** and a few **inconsistent hand-rolled specs**:

1. **Chip selection morph snaps** (verified against the resolved material3 1.5.0 artifact: chip classes carry no shape/color animation) — every tag chip row (library filter bar, keyboard panel, editor sheet) flips 12dp↔pill shape and fill color instantly. This is the app's most repeated interaction and the biggest M3 Expressive gap.
2. **Library grid content changes snap** — import, delete, bulk-delete, filter/tag change, and selection-mode entry swap items with no placement/fade animation (Tag manager already uses `animateItem()`; the library grid does not).
3. **Small conditional surfaces pop in instantly** — selection toolbar + check badges, the enable-keyboard banner, tag rename field, IME helper strip.
4. **Two hand-rolled springs** (`TagManagerScreen` kebab anchor, `TagSpawnCard` spawn row) violate the "never hand-roll damping constants" rule; `PreviewSheet`'s 490f spring is hand-rolled but documented and justified (70% of standard, no overshoot) — keep.
5. **Dialogs get platform-window animation only** — verified: material3 1.5.0 `AlertDialog` has no built-in enter/exit animation, so destructive confirms and the backup dialog shell ride the system window fade/scale. Acceptable baseline; optional token-driven scale/fade for consistency (Wave 3).
6. **Reduced motion**: verified in the resolved animation-core artifact that `Animatable.animateTo` and `Transition` apply the platform duration scale — springs and tweens **auto-snap** under reduced motion. The repo's three explicit `ValueAnimator.areAnimatorsEnabled()` checks are redundant-but-harmless; no surface is missing reduced-motion coverage.

Everything M3 provides built-in (Switch, ToggleButton groups, Slider, Snackbar, ModalBottomSheet drag/scrim, DropdownMenu, two-state FAB morph, LoadingIndicator blob) stays as-is, per the "prefer component built-in motion" rule.

## Research takeaways (official docs + Morphe, per owner guidance 2026-12-30)

- **M3 motion physics system** (m3.material.io/styles/motion/overview/how-it-works, May 2025): two preset schemes — `expressive` (overshoot/bounce, "hero moments and key interactions") and `standard` (minimal bounce, utilitarian); spatial tokens (position/size/rotation/shape — overshoots) vs effects tokens (color/opacity — never overshoots), each in fast/default/slow speeds; 21 Material components use the scheme by default. Custom motion should use the scheme's tokens, not copied constants. This matches the repo's existing convention exactly.
- **Morphe manager** (`MorpheApp/morphe-manager`, `ui/screen/shared/Animations.kt` — credible M3 Expressive example): centralizes every transition in one `Animations` object so "changing these values updates every dialog animation at once"; notable treatments worth borrowing (as token-driven equivalents, not Morphe's tween constants): `dialogEnter = fadeIn + scaleIn` (dialogs pop, not just fade), `animateItem` placement springs so filtered/reordered lists **settle instead of jumping**, `fadeThrough` for swapping unrelated content in the same place (old content gone before new fades in — never crossfaded through each other), staggered chip entrances, and a scale-out predictive-back exit. Morphe uses fixed tween durations; Reactum's directive is `motionScheme` tokens — take the treatments, keep the tokens.
- **Resolved-artifact verification** (material3 1.5.0 classes.jar, animation-core 1.13.1 classes.jar, inspected via javap):
  - Chip composables reference no animation APIs → selection shape/color changes are instant; the `ExpressiveChipShapes` morph has no built-in animator.
  - `AlertDialogKt$AlertDialogImpl*` references no animation APIs → no built-in dialog enter/exit motion.
  - `SuspendAnimationKt.animateTo` / `Transition.animateTo` read `getDurationScale` from the coroutine context → all finite specs (including springs) snap under platform reduced motion; explicit `areAnimatorsEnabled()` checks are belt-and-braces.
- Experimental APIs are acceptable per owner guidance when they give proper M3E behavior — but the artifact scan found no expressive chip/dialog motion APIs in 1.5.0 to opt into, so the fixes below are custom wrappers over tokens, not opt-ins.

## Current conventions in code (what to preserve)

| Pattern | Where | Spec used |
|---|---|---|
| Theme scheme | `ui/theme/Theme.kt` | `MotionScheme.expressive()` |
| Nav enter/exit/pop/predictive | `ui/nav/ReactumNav.kt` | `defaultSpatialSpec<IntOffset>` slide + `defaultEffectsSpec<Float>` fade, ⅓ partial exit |
| Search pill unroll + glyph morph | `LibraryScreen.kt` (`LibraryHeaderBar`, `MorphMagnifier`) | `defaultSpatialSpec` width/travel, `fastEffectsSpec` title alpha |
| Two-state Import FAB | `LibraryScreen.kt` | M3 built-in AnimatedContent bounds/opacity morph |
| Drag-tile lift | `LibraryScreen.kt` (`LibraryGrid`) | `fastSpatialSpec` scale + elevation, draw-only |
| Editor sheet pop-in | `ImageEditorSheet.kt` | `Animatable` + `defaultSpatialSpec`, draw-only translationY, explicit reduced-motion check |
| Info↔edit morph | `ImageEditorSheet.kt` | `AnimatedContent` + `defaultSpatialSpec<IntSize>` SizeTransform + fade in/out |
| Share-mode dialog | `ShareModeDialog.kt` | local `standard()` scheme; `defaultSpatialSpec` rect morph from row card + `defaultEffectsSpec` scrim |
| Theme reveal | `ThemeReveal.kt` | `defaultSpatialSpec` radius wipe; ambient changes instant by design |
| Preview drawer | `PreviewSheet.kt` / `HandleBar.kt` | hand-rolled `spring(490f, 0.9)` — documented 70%-of-standard, no overshoot; chevron fold derives from the same progress |
| Edge fades | `HorizontalScrollEdgeFades.kt` | `defaultEffectsSpec` alpha, explicit reduced-motion check |
| Connected toggle groups | `SettingsScreen.kt` | local `standard()` damping (documented: expressive overshoot flashes squared silhouette) |
| Tag list placement | `TagManagerScreen.kt` | `Modifier.animateItem()` (library default spec) |
| M3 built-ins | Switch, Slider, Snackbar, ModalBottomSheet, DropdownMenu, LoadingIndicator, AlertDialog (platform window) | component defaults |

## Inventory: surface → current state → proposed treatment

Priority: **H** = high value/low risk, **M** = medium, **L** = low/optional. Risk = chance of jank, test churn, or behavior regression.

### Chips & filters

| Surface / action | Current | Proposed (tokens) | Why | P / Risk |
|---|---|---|---|---|
| Chip select/deselect — shape morph (library `TagChipRow`, keyboard `KeyboardTagChips`, editor sheet chips) | **Instant snap** 12dp↔pill↔8dp (verified: no built-in animation) | Shared `ExpressiveTagChip` wrapper in `:keyboard-ui`: animate the shape's corner radii (`Animatable` radius + `RoundedCornerShape`/`CircleShape` blend) on `fastSpatialSpec`, keep `ChipShapes` semantics | M3E chips spec is a shape morph; this is the app's most-repeated interaction; one wrapper serves all three rows | H / M (shape interpolation needs care; press-state 8dp can stay instant if it fights the spring) |
| Chip select/deselect — fill/border color | **Instant snap** | `animateColorAsState` on `fastEffectsSpec` (container + content + border) inside the same wrapper | Color/opacity = effects spec, no overshoot; pairs with the shape morph | H / L |
| Filter/tag change → grid contents | **Instant swap** | Wave 2: placement/fade on grid items (below) | List settles instead of jumping (Morphe `animateItem` takeaway) | M / M |

### Library screen

| Surface / action | Current | Proposed | Why | P / Risk |
|---|---|---|---|---|
| Grid item add/remove/filter reflow (`LibraryGrid` itemsIndexed) | **Instant** (no `animateItem`) | `Modifier.animateItem()` per cell with token placement/fade specs — same precedent as `TagManagerScreen`; verify interplay with `ReorderableItem` drag offsets (Tag manager proves the combination works) | Import/delete/filter changes should settle, not jump; keyed items make placement animation safe | M / M (drag interplay) |
| Reorder drop/settle | Library-provided: `ReorderableItem` tracks the finger + springs the dragged tile; committed order reflow snaps | After drop, the reflow itself gets the placement animation from the row above; confirm settle feel on emulator | Continuity: the tile should land, not teleport | M / L |
| Selection mode entry/exit (`SelectionToolbar`) | **Instant** appear/disappear | `AnimatedVisibility`: `expandVertically` + `fadeIn`/`fadeOut` on `defaultSpatialSpec`/`fastEffectsSpec` | Toolbar is a state change with causality (long-press → tools) | H / L |
| Selection check badge per cell | **Instant** pop | `AnimatedVisibility` scale-in (`fastSpatialSpec`, slight overshoot = the "pop") + fade | Small control popping in place is the canonical expressive moment (Morphe `popEnter`) | H / L |
| Enable-keyboard banner show/hide (IME enabled poll flip) | **Instant** appear/disappear; grid shifts under it | `AnimatedVisibility` `expandVertically`/`shrinkVertically` + fade, `defaultSpatialSpec` + `fastEffectsSpec` | Banner removal reflows the grid — folding explains the shift | H / L |
| Empty state ↔ grid (first import, filter yields zero) | **Instant** overlay swap | `AnimatedContent` fade-through (old gone before new fades in) on effects spec | Unrelated content in the same slot must never crossfade through each other (Morphe `fadeThrough`) | L / L |
| Search clear "X" appear/disappear | Instant | **Keep instant** — slot is reserved (no reflow), tiny control, ripple is the feedback | Motion would add nothing; avoids over-animation | — / — |
| GIF badge | Instant | **Keep instant** — static content marker | Not a state transition | — / — |
| Import FAB two-state | M3 built-in morph | **Keep** | Built-in, token-driven | — / — |
| Snackbar, destructive `AlertDialog` | M3/platform built-in | **Keep** (Wave 3 optional: dialog scale/fade, see below) | Built-in feedback hierarchy | — / — |

### Settings screen

| Surface / action | Current | Proposed | Why | P / Risk |
|---|---|---|---|---|
| Theme / grid-columns connected groups | M3 built-in shape/color morph, damped by local `standard()` | **Keep** (documented decision) | Overshoot flashes the squared silhouette | — / — |
| Wallpaper-colors / seed Switch, keyboard-size Slider | M3 built-in | **Keep** | Built-in fast-spatial/effects motion | — / — |
| Theme tap → reveal | `ThemeReveal` token wipe | **Keep** | Reference implementation | — / — |
| Share row → mode dialog | `ShareModeDialog` container morph | **Keep** | Reference implementation | — / — |
| Preview drawer expand/collapse | `PreviewSheet` spring (documented) | **Keep** spring as-is; it auto-snaps under reduced motion via duration scale (verified) | Justified hand-roll; no token expresses "70% stiffness" | — / — |

### Tag manager

| Surface / action | Current | Proposed | Why | P / Risk |
|---|---|---|---|---|
| Kebab anchor scale while menu open | Hand-rolled `spring(MediumLow, MediumBouncy)` | Replace with `motionScheme.fastSpatialSpec()` (expressive bounce preserved) | Rule: never hand-roll damping constants; behavior nearly identical | H / L |
| Spawn row (FAB → inline create card) | Hand-rolled `spring(MediumLow)` expand/shrink + plain fade | `defaultSpatialSpec` on expand/shrink + `fastEffectsSpec` fade via the shared pattern | Same rule; token consistency | H / L |
| Rename: row ↔ inline field | **Instant** content swap | `AnimatedContent` crossfade/size morph on tokens — editor-sheet precedent (`defaultSpatialSpec<IntSize>` + fade) | Morph-in-place is the established sheet pattern | M / L |
| List reorder placement | `animateItem()` (library default) | **Keep**; optionally align its specs with the library grid's (Wave 2) | Consistency between the two reorderable lists | L / L |
| Delete confirm dialog, smart-tag Switch, DropdownMenu | M3/platform built-in | **Keep** | Built-in | — / — |

### Keyboard surfaces

| Surface / action | Current | Proposed | Why | P / Risk |
|---|---|---|---|---|
| IME window show/hide, tile tap → insert, backspace | Platform IME behavior / instant | **Keep instant** — task completion must never be delayed by motion; insertion feedback is the target app's | Rule: motion never delays task completion | — / — |
| Chip row select morph | Instant (same chip gap) | Fixed by the shared `ExpressiveTagChip` wrapper | Same as library chips | H / (shared) |
| Edge fades on chip viewport + image strip | Token effects spec | **Keep** | Reference implementation | — / — |
| Handle chevron fold | Derived from drawer progress | **Keep** | Tracks the sheet 1:1 | — / — |

### Dialogs (cross-cutting, Wave 3 / optional)

Verified: material3 1.5.0 `AlertDialog` has no built-in enter/exit animation; the app's destructive confirms (`LibraryScreen`, `ImageEditorSheet`, `TagManagerScreen`) and the `BackupDialogs` shell ride the platform window fade/scale. `ShareModeDialog` already has a richer token morph. Options, in order of preference: (a) leave as-is — platform default is respectable and zero-risk; (b) a shared token-driven `scaleIn(initialScale ≈ 0.9) + fadeIn` container on `defaultSpatialSpec`/`fastEffectsSpec` applied to `BackupDialogScaffold` and the confirm dialogs (Morphe `dialogEnter` takeaway). Decide in Phase 2 review; default recommendation: **(a) for AlertDialogs, (b) only if the inconsistency is judged jarring on device**.

### Accessibility / reduced motion

- Verified: compose-animation applies the platform duration scale inside `animateTo`/`Transition` → every finite spec (springs included) auto-snaps with animations off. No new surface needs an explicit check; the three existing ones (`ImageEditorSheet`, `ThemeReveal`, `HorizontalScrollEdgeFades`) may stay as-is.
- New `AnimatedVisibility`/placement work above must not gate information: banner/toolbar/badges keep their semantics and testTags in both states (already the case).
- No motion-only communication introduced; status stays in text/icons.

## Implementation plan (waves)

**Shared helpers first (avoid one-off specs):**
- `:keyboard-ui` `ExpressiveTagChip` — the animated chip wrapper (shape-radius `Animatable` + color effects), consumed by `TagChipRow`, `KeyboardTagChips`, and the editor sheet's chip row. Opt-in/`@ExperimentalMaterial3Api` acceptable per owner guidance if any 1.5.0 API needs it.
- A tiny motion-helpers seam (e.g. `keyboard-ui` or `app/ui/components`) only if Wave 2 needs shared placement specs; otherwise inline token specs at call sites, matching existing style.

**Wave 1 — high value, low risk (pure additions, no geometry risk):**
1. Chip morph wrapper + swap into all three chip rows.
2. `SelectionToolbar` + check-badge `AnimatedVisibility` (library).
3. `EnableKeyboardBanner` fold in/out.
4. Kebab anchor + `TagSpawnCard` springs → tokens.

**Wave 2 — medium risk, verify on device:**
5. `LibraryGrid` `animateItem()` placement/fade (import/delete/filter reflow + reorder settle); run `ReorderTest`, `LibraryScreenTest`.
6. Tag rename `AnimatedContent` morph; run `TagManagerTest`.

**Wave 3 — optional/decision-gated:**
7. Dialog scale/fade container (only if Wave 1–2 device review shows the platform default reads inconsistent).
8. Empty-state fade-through; IME helper strip slide/fade (L).

Each wave: one commit, `feat:` scope per surface group; TODO item 4 checked off only when all accepted waves land.

## Test / verification plan

- **Instrumented (emulator-5554 only, never a phone):** existing UI suite classes stay green (`LibraryScreenTest`, `ReorderTest`, `ImageEditorSheetTest`, `TagManagerTest`, `SettingsScreenTest`, `NavigationTest`, `BackupDialogsTest`, `PreviewPanelTest`); add/extend only where a behavior contract changes (e.g. banner fold keeps `enable-keyboard-banner` tag present while shown). Animation timing is not assertable in Compose tests — do not add clock-pinning tests.
- **Reduced motion:** with `adb shell settings put global animator_duration_scale 0`, confirm new surfaces snap (banner, toolbar, badges, chips) and nothing loops; restore scale to 1 after.
- **Visual smoke on emulator-5554:** chip morph, selection pop, banner fold, spawn row, rename morph, grid reflow on import/filter/delete, reorder drop settle; light + dark; standard contrast. Evidence stays in gitignored `tmp/` (screenshots/dumps), never committed; no device models/serials/paths in any committed file.
- **Build gate:** `./gradlew build` (ktlint + detekt) at each wave boundary; docs-only Phase 1 commit skips CI per repo rules.

## Phase 2 status (implemented 2026-12-31, owner decisions applied)

Owner settled the open questions (2026-12-31): dialogs stay on the platform default (no
custom scale/fade); empty-state fade-through and IME helper strip slide/fade are accepted;
chip press state stays instant; the shared wrapper goes in all three chip rows; selection
logic stays immediate (visual morph only). TODO item 4 stays unchecked until owner review.

- Wave 1 (`656e7c6`): `ExpressiveTagChip` wrapper in `:keyboard-ui` (corner-radius
  `Animatable` 12dp↔pill on `fastSpatialSpec`, colors on `fastEffectsSpec`; measured-height
  pill target; pressed 8dp instant; disabled chips render component defaults), swapped into
  `TagChipRow`, `KeyboardTagChips`, editor sheet; banner + selection toolbar folds; check
  badge pop; kebab anchor + `TagSpawnCard` springs → tokens.
- Wave 2 (`f01e9c7`): shared `animatedItemPlacement()` helper (`defaultSpatialSpec`
  placement + `fastEffectsSpec` fades) applied to `LibraryGrid` and the tag-manager list
  (replacing its default `animateItem()`); `ManualTagRow` rename swap → `AnimatedContent`
  size-morph + fade (editor-sheet precedent).
- Wave 3 (`6123e02`): empty-state hero fade-through (overlay-only `AnimatedVisibility`
  fade; the grid side rides the shared placement fade); `ImeHelperStrip` gains built-in
  slide/fade show/hide (`visible` param; all four call sites converted from if-gates).
  Dialogs: platform default kept per owner decision.
- Deviations from the plan above: the placement helper is a composable-returning-lambda
  (`Modifier.animatedItemPlacement()`) because `animateItem` is a `LazyItemScope` extension
  and specs must be read in composable context; the chip wrapper is split into private
  helpers to satisfy detekt's LongMethod.

## Out of scope / explicitly kept

- IME platform behavior (window show/hide, insertion, predictive back).
- M3 built-in component motion (all of it) and the documented `standard()` local overrides.
- `PreviewSheet`'s justified 490f spring; `ThemeReveal`'s instant ambient apply.
- No new dependencies; no experimental-API adoption unless a Wave needs one and the owner approves.