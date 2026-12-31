# UI design — Compose component selection guide

**Source of truth:** `.omp/skills/material-expressive-skill` (`SKILL.md` + `references/components-and-patterns.md`, `design-foundations.md`, `motion-and-feedback.md`, `compose-recipes.md`, `api-version-matrix.md`, `accessibility-and-internationalization.md`), cross-checked via Context7 / m3.material.io. Task before treatment: pick components by behavior and semantics, not novelty.
**Stack:** `androidx.compose.material3:material3` **1.5.0** stable (via Compose BOM `2026.12.00`). Project direction: Reactum brand palette (default) + optional Material You dynamic color + `MotionScheme.expressive()`.
**Rules:** every API named below is used in this repo (see §9) or verified against the resolved 1.5.0 artifact. Never invent APIs. Gating in the resolved 1.5.0 artifact: `LoadingIndicator` and `MaterialShapes` carry `@ExperimentalMaterial3ExpressiveApi`; the `Wavy*` progress indicators are UNGATED (no experimental annotation — correction, 2026-12-29). All expressive APIs are adopted on production surfaces, each behind one contained wrapper file that localizes its opt-in (§9).

## 1. Selection controls

| Situation | Use | Exact API |
|---|---|---|
| Mutually exclusive, 2–3 short options, all visible at once (settings trailing slot) | Connected `ToggleButton` group | `ToggleButton(checked, onCheckedChange, shapes)` in `Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween))`; shapes from `ButtonGroupDefaults.connectedLeadingButtonShapes()` / `connectedMiddleButtonShapes()` / `connectedTrailingButtonShapes()` (return `ToggleButtonShapes`); opt in `ExperimentalMaterial3Api`; tag each button `role = Role.RadioButton` |
| Mutually exclusive, >3 options or long labels | Radio list | `RadioButton(selected, onClick = null)` in a clickable `Row` with `semantics(mergeDescendants = true) { role = Role.RadioButton }` |
| Single-choice nested inside a settings row | Radio dialog | `AlertDialog(onDismissRequest, confirmButton = {}, title, text)` — select-to-apply-and-close, no confirm button |
| Filter / tag toggles | Chips | `FilterChip(selected, onClick, label, shapes)` in a horizontally scrollable `Row`; `shapes` = `ExpressiveChipShapes` (`:keyboard-ui`) — 12dp rest, pill selected, 8dp pressed |
| Choice inside an edit form | Chips in a sheet | `ModalBottomSheet(onDismissRequest)` containing `FilterChip`s (same `ExpressiveChipShapes`) |

- **Per-smart-tag keyboard visibility** (2026-12-27): smart tags carry `hiddenOnKeyboard` (Room v4; Tag manager trailing Switch "Show on keyboard"). Keyboard surfaces — the IME chip row (provider `smartTagsCsv` subselect) and the preview drawer (both hosts read `LibraryRepository.observeKeyboardVisibleTagNames`) — drop hidden tags; the library filter bar and Tag manager keep them (chip-only scope: matching images stay under "All").
- Segmented buttons are deprecated in Expressive → connected `ToggleButton` groups. Nav rails are for app-level navigation, never in-page selection.
- Keep sizes/shapes uniform within a group; vary only for hero moments.

## 2. Layout chrome

| Situation | Use |
|---|---|
| Screen shell | `Scaffold(containerColor, topBar, snackbarHost, floatingActionButton)`; tint the canvas `colorScheme.surfaceContainer` so grouped containers read as distinct surfaces (variant C, `planning/color-contrast-spec.md` §2 — top bars share the canvas role, seamless) |
| Settings-style screen, large title | `LargeTopAppBar(title, navigationIcon)` |
| Content screen with actions | `TopAppBar(title, actions)` — small, start-aligned title; center-aligned bars only for branding-focused screens (per M3) |
| Settings-style list | Per-row card pattern (shipped in 5f24439 after user iteration): each row is its own `Surface(color = colorScheme.surfaceBright)` on the tinted canvas (variant C, color spec §2 — cards lift one tonal step above the `surfaceContainer` page); ~2dp canvas-colored gaps between cards (`Arrangement.spacedBy(2.dp)`); cards in a CONNECTED group square their gap-facing corners so the group reads as one rounded rectangle split by the hairline gaps — first card rounds top corners only, last rounds bottom corners only, middle fully square, single cards stay fully rounded (`SettingsCardCorner` + `settingsCardShape`, reusing `MaterialTheme.shapes.medium`'s radius, in `SettingsScreen.kt`); section labels OUTSIDE the cards on the canvas between groups; NO hairlines/dividers inside cards (rejected in iteration — separation reads as shape/edge, spacing-only grouping was also rejected); rows ≥72dp, 16dp side margins. Exception: a short section may share ONE card across its rows with 2–4dp internal spacing. The page ends in a centered footer on the canvas — no card, no header: GitHub link (`bodyMedium`, primary, underlined, tap target = the link) over version (`bodySmall`, `onSurfaceVariant`), `Alignment.CenterHorizontally`, 4dp internal spacing (2026-12-28 user decision replacing the old About card). Grouped single-container lists remain for other list types where this guide names them. Paired actions share ONE card instead of stacked rows: two equal-width icon cells (icon over `labelLarge`) split by a full-height 2dp canvas-colored seam under a group headline/supporting pair (`BackupPairCard`, 2026-12-29 owner feedback) |
| Settings row anatomy | headline `bodyLarge` + supporting `bodyMedium` (`onSurfaceVariant`) + trailing control; whole row is the tap target |
| Link inside a settings card / footer | Underlined `Text` (`colorScheme.primary`, `textDecoration = TextDecoration.Underline`, `bodyMedium`) + `Modifier.clickable`; tap target is the link, not the row or page (footer GitHub entry) |
| Primary contextual action | `ExtendedFloatingActionButton(onClick)` with `Icon` + `Text` |
| Top app bar (library) | Custom 64dp header (stable APIs only): app-name title (`Reactum`, `titleLarge`) left; actions left→right search (tag `search`) → settings → debug (debug build only), fixed in place. Tapping search morphs one continuously composed node from the action slot into a 56dp `surfaceBright` pill unrolling leftward across the title area (16dp left inset matching the title, trailing edge anchored at the action cluster; `defaultSpatialSpec` spring on width, title cross-fades out; reduced motion snaps): the node's glyph morphs `Icons.Filled.Search` ↔ `Icons.Filled.Close` (crossfade + ±45° rotation, 1.07dp optical nudge on the magnifier, no tap ripple) while gliding into the pill's leading slot (tap closes and clears the query); `BasicTextField` query + conditional trailing clear X (`search-clear`); the action cluster never moves; system back collapses rightward, clears the query, and restores the title |
| Reorderable image grid | `LazyVerticalGrid` + `itemsIndexed` + `rememberReorderableLazyGridState` / `ReorderableItem` (sh.calvin.reorderable); drag handle = transparent 20dp strip on each tile's bottom edge with one centered capsule (36×8dp, fully rounded, charcoal scrim 0xFF202020@0.55 fill + 1dp white@0.40 hairline rim — fixed colors, arbitrary images behind; the charcoal scrim reads on light tiles while the white rim carries the edge on dark tiles (owner-selected Option C, 2026-12-29); earlier iterations: invisible strip → "reorder doesn't work", dark pad stood out, plain white washed out on light tiles, then the white@0.85/black@0.40 pill read too loud); dragged tile gets a picked-up treatment (1.08 scale + 8dp elevation shadow, draw-time only, motionScheme-animated; owner 2026-12-29 bumped from 1.05/6dp — "try more"); handle hidden while multi-select is active (delete mode has no reorder; strip would compete with taps); crossings mutate an in-memory working order synchronously (reorderable's onMove contract) and Room persists the final order once on drag stop — per-crossing writes raced the drag and oscillated tiles sideways (2026-12-29) |
| Destructive confirmation | `AlertDialog` with `confirmButton` / `dismissButton` = `TextButton` |
| Status/backup dialog (progress, summary, mode, failure notice) | Shared `Dialog` + `Surface` shell (surfaceContainerHigh, 28dp radius): status icon badge (32dp, `primary`/`error`) + centered `headlineSmall` title + content + single action; stats as emphasized-number cells; failure lists per entry (name + reason), scrollable past 180dp (`BackupDialogs.kt`); progress uses `LinearWavyProgressIndicator` (ungated in 1.5.0; fixed 240dp container width) |
| Stepped setting (4 stops) | `Slider(value, onValueChange, valueRange, steps)` — material3 1.5.0 `steps` counts values BETWEEN the endpoints, so 4 endpoint-inclusive stops = `steps = 2` (verified against the resolved artifact: `tickFractions = steps + 2` ticks at `i/(steps+1)`) |

## 2a. Keyboard size (derived geometry)

- **Setting** (2026-12-27, settled after 3 grill rounds): "Keyboard" section in Settings → "Keyboard size" row (stepped slider), Short..Tall, step s ∈ {0,1,2,3}, default **2**; testTag `keyboard-height-step`. Persisted as DataStore key `keyboard_height_step`, surfaced to the IME through the provider settings query column `keyboard_height_step` (same seam as `gridColumns`).
- **Formula** (single source of truth: `keyboard-ui/.../KeyboardGeometry.kt` — `keyboardTilesAcross`/`keyboardTileSize`/`keyboardContentHeight`/`keyboardSurfaceHeight`): n(s) = 5.4 − s tiles visible across, peek included; tileW(s, screenW) = (screenW − 16dp gutter − 4dp × ⌈n−1⌉ gaps) / n; content height = tileW / ASPECT + 56dp chips + 16dp padding = tileW + 72dp (`KEYBOARD_TILE_ASPECT = 1f`, square today).
- **Clamps**: 48dp tap-target floor on tileW; total height capped at 45% of the CURRENT window height (runtime `LocalConfiguration`, never a baked constant — tracks split-screen/rotation). Neither fires on emulator portrait at any step.
- **Peek rationale**: n ≥ 2.4 at s=3 always shows ≥ 40% of the third tile — the peek stays an affordance, never a sliver. Replaces the fixed 152dp tile / 224dp surface of 6862bd5.
- **Preview == IME**: the preview drawer (`PreviewSheet`) derives its panel height from the same `keyboardSurfaceHeight` function at the user's step; drift guards parameterized over s ∈ {0..3} pin both sides (`KeyboardPanelTest.renderedSurfaceHeightMatchesKeyboardHeightConstant`, `PreviewPanelTest.previewPanelHeightEqualsRealKeyboardHeight`).
- **Hosted on two screens** (2026-12-27): the same `PreviewSheet` (collapsed handle strip + expandable drawer) is hosted bottom-center on BOTH Library and Settings, driven by the same persisted `previewExpanded` flag — expanding on one screen opens expanded on the other. On Settings the drawer is the live feedback surface for the screen's own controls (keyboard-size slider resizes it, theme/Material You re-theme it, grid columns reach it) while it is open; Back collapses the drawer before popping.

## 3. Motion

- **Default to motion:** motion is a core part of M3 Expressive, not optional polish. For every interaction/state change — sheets, dialogs, menus, search expansion, chip/selection changes, theme swaps, reorder/drop, navigation/preview transitions — add purposeful motion via the `motionScheme` tokens for continuity and feedback, snapping under reduced motion. Motion serves the state change: never animate for its own sake or to delay task completion (owner directive 2026-12-30).
- Theme level: `MaterialTheme(motionScheme = MotionScheme.expressive())` — spatial springs with overshoot (project direction, `Theme.kt`).
- Custom animation: `MaterialTheme.motionScheme.defaultSpatialSpec<T>()` for position/size (springs overshoot); `defaultEffectsSpec<T>()` for color/opacity (no overshoot). Never hand-roll tweens or damping constants.
- Damp with a local `MotionScheme.standard()` when expressive bounce would miscommunicate state — the expressive `fastSpatial` spring overshoots the connected-group shape morph, flashing the squared resting silhouette before the pill settles (`ConnectedGroupScope`, `SettingsScreen.kt`).
- Prefer component built-in motion; animate only when movement explains state/continuity; never delay task completion; respect reduced motion.
- Library image info sheet pops in by sliding up from below the bottom screen edge on the theme's `defaultSpatialSpec` (the overshoot is the "pop") — a draw-only `translationY`, so it never affects layout or hit-testing; snaps in under reduced motion (`ImageEditorSheet.kt`). Dismissal keeps M3 defaults (drag animates, scrim/back snap).

## 4. Shape

- Token scale `MaterialTheme.shapes.extraSmall` → `extraLarge`; never ad-hoc corner radii.
- Grouped-list container: `shapes.medium`; large in-hierarchy confirm card: `shapes.extraLarge`.
- Expressive decorative shapes / `MaterialShapes`: `@ExperimentalMaterial3ExpressiveApi` in 1.5.0 (the `RoundedPolygon.toShape()` seam included; `androidx.graphics.shapes` geometry itself is ungated). The empty-library hero uses the shared monochrome flower mark (`keyboard-ui` `ic_reactum_flower`, the same source of truth as the IME open-app icon, §8) via `Icon` at 96dp tinted `primary` at alpha 0.65 (`HERO_TINT_ALPHA`, owner 2026-12-29: `primaryContainer` read too subtle) — one brand mark, no experimental opt-in. History: `MaterialShapes.Flower` is fixed at eight petals and the `toShape()` seam produces an unrotatable phase on device (measured: view rotation no-ops on the clipped node) → rejected; a custom Canvas polar bloom was tried and retired (owner read it as a gear). Decorative (`contentDescription = null`). Never ad-hoc decoration.

## 5. Color

- **Brand palette is the default** (2026-12-26, `planning/color-palette-proposals.md` P1 · 蘇芳香 Terracotta): static `BrandPalette.light`/`.dark` in `:keyboard-ui`; the only file allowed to carry palette hex. Dynamic (Material You) is a user opt-in ("Material You" setting → `dynamicLightColorScheme(context)` / `dynamicDarkColorScheme(context)`, native at minSdk 31) honored by the app theme, the preview, and the IME alike.
- Semantic roles only (`primary`, `surface`, `surfaceContainer`, `surfaceContainerLow`, `onSurface`, `onSurfaceVariant`, `error`, …); `on-*` roles guarantee contrast against their container. No static hex in UI code outside `BrandPalette.kt`.
- Test every screen under light/dark and the user's standard/medium/high contrast; check pairings after the runtime palette resolves.
- Never signal meaning with color alone.
- **Variant C mapping** (`planning/color-contrast-spec.md` §2, approved 2026-12-25): page canvas `surfaceContainer`; top bars the same role (seamless); cards `surfaceBright`; emphasis elements carry accent fills — selected chips `primary`/`onPrimary` (all chips; smart included — user override 2026-12-27, no tertiary tint; the sparkle icon carries smart identity), import FAB `primary`/`onPrimary`, enable-keyboard banner `primaryContainer`, section labels `primary`; unselected chips keep 1.5.0 defaults with an explicit `outline` border (the default `outlineVariant` fails 3:1). Same mapping in dark.
- **Row edge fade** (2026-12-27, library parity; image strip added 2026-12-29; symmetric + animated on every row 2026-12-30): one shared helper (`HorizontalScrollEdgeFades`, `HorizontalScrollEdgeFades.kt`) drives every horizontally scrolling row — the library filter bar (48dp `TAG_FADE_WIDTH_DP`, fading into the pencil seat) and the IME action row's chip viewport + image strip (24dp `ROW_FADE_WIDTH_DP`, narrower: buttons/gutter bound the viewport where the library had a dedicated seat). Each edge shows its fade only while content hides in that direction (`ScrollState.canScrollBackward`/`canScrollForward`; neither when the row fits, both mid-scroll), alpha animated in from 0 on the theme's effects spec (snapped under platform reduced motion) so a fade never pops in abruptly; overlaid, never stretches the row (`height(IntrinsicSize.Min)` on the action row); RTL mirrors alignment and gradient colors. Chips-only preview bar stays unfaded (nothing occludes its chips).
- **Chip shape morph** (2026-12-27, option b — M3 Expressive selection morph, `tmp/m3-chip-shape-research.md`): every tag chip (keyboard panel, library filter bar, editor sheet) uses `ExpressiveChipShapes` (`keyboard-ui/.../ExpressiveChipShapes.kt`) via the material3 1.5.0 `FilterChip(shapes = …)` overload — unselected 12dp rounded rectangle (`RoundedCornerShape(12.dp)`, Expressive raised the 8dp baseline), selected fully-rounded pill (`CircleShape` = CornerFull), pressed 8dp (`RoundedCornerShape(8.dp)`). The overload is not `@ExperimentalMaterial3ExpressiveApi`-gated in the resolved 1.5.0 artifact, so no opt-in. Emphasis fills/borders above are unchanged.
- **Emphasis rule:** emphasis = accent color + emphasized type together (`titleLargeEmphasized` / `headlineMediumEmphasized`, weight 500) on screen titles and accent-filled controls; hierarchy still comes from tonal surface steps, never from hex or shadows.

## 6. Typography

- `headlineMedium` — screen titles / onboarding hero; `bodyLarge` — row headlines; `bodyMedium` — supporting text, indicators, labels; `bodySmall` — status footnotes.
- Hierarchy via scale + weight, not decoration; never clip at large text sizes; never encode meaning in typeface alone.

## 7. Feedback

| Situation | Use |
|---|---|
| Transient confirmation (import summary/failure, seed demo) | `SnackbarHostState().showSnackbar(...)` + `SnackbarHost(snackbarHostState)` in `Scaffold` — wins over Toast: accessible, in-hierarchy, supports actions. A single successful picker import is silent: the grid update is the confirmation; summaries and failures keep the snackbar |
| Destructive / high-risk confirmation | `AlertDialog` (modal interruption) |
| Persistent state (keyboard enabled/disabled) | Inline on the library screen (enable banner — the single enable CTA; the empty state carries only hero + import) — not a snackbar |

Feedback hierarchy (skill): inline state < component state < transient message < modal interruption. Never a dialog for routine success.

## 8. Accessibility floors

- Touch targets ≥48dp: `Modifier.minimumInteractiveComponentSize()` on compact controls (buttons, text links); grouped-list rows are ≥72dp anyway.
- Contrast: 4.5:1 normal text, 3:1 large text and non-text; recheck after dynamic color resolves.
- Semantics: `role = Role.RadioButton` (toggle groups, radio rows); `semantics(mergeDescendants = true)` for rows; descriptive `contentDescription` for icon-only `IconButton`s.
- IME action-row icons (2026-12-27): backspace = `Icons.AutoMirrored.Outlined.Backspace` (outlined weight); previous-keyboard = `Icons.Outlined.KeyboardAlt` (outlined weight; the resolved icon artifact has no dedicated keyboard-switch glyph — keyboard_alt reads as keyboard switch). The old open-app flower mark stays only on the empty-state Open-app button (`keyboard-ui/src/main/res/drawable/ic_reactum_flower.xml`, simplified from `design/reactum-logo.svg` — white fill + SRC_IN tint, so `Icon`'s default `LocalContentColor` tints it like any material icon). The previous-keyboard button replicates the standard `IconButton` seat (48dp target, `smallContainerSize`, circular clip/ripple) on `combinedClickable` so tap (switch to previous IME, picker fallback) and long-press (system picker) share one semantics node with distinct accessibility labels. Not ExitToApp.
- Respect reduced motion; never make information reachable only through motion.

## 9. Where these live in the repo

| Pattern | File |
|---|---|
| Per-row card settings list (tinted canvas, 2dp gaps, labels on canvas; page footer = centered GitHub link + version on the canvas) + paired backup card | `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` |
| Backup dialog shell + summary/progress/mode/error dialogs (wavy progress) | `app/src/main/kotlin/app/pjb/reactum/ui/settings/BackupDialogs.kt` |
| Connected `ToggleButton` group in trailing slot (local `standard()` motion) | same |
| Share-mode radio dialog (select-to-apply-and-close) | same |
| Brand palette (default) + dynamic-color opt-in branch + `MotionScheme.expressive()` theme | `app/src/main/kotlin/app/pjb/reactum/ui/theme/Theme.kt` + `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/BrandPalette.kt` |
| Import `ExtendedFloatingActionButton`, bulk-delete confirm | `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` |
| M3 Expressive wrappers (localized opt-ins): `LoadingIndicator` first-load state; shared monochrome logo hero (no opt-in) | `app/src/main/kotlin/app/pjb/reactum/ui/components/LibraryLoadingIndicator.kt` + `app/src/main/kotlin/app/pjb/reactum/ui/library/EmptyStateHero.kt` |
| Tag `FilterChip` row | `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt` (panel chips) + `app/src/main/kotlin/app/pjb/reactum/ui/components/TagChipRow.kt` (library filter bar); shape morph shared via `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/ExpressiveChipShapes.kt` |
| Keyboard-size derived geometry (§2a) + stepped slider | `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt` (formula) + `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` (slider) + seam: `LibraryContract.COL_KEYBOARD_HEIGHT_STEP` → `LibraryClient.keyboardHeightStep()` |
| Preview drawer host wiring (Library + Settings, shared `previewExpanded`) | `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` + `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt`; sheet + dismiss layer in `app/src/main/kotlin/app/pjb/reactum/ui/preview/PreviewSheet.kt` |
| Edit `ModalBottomSheet` + destructive `AlertDialog` confirm | `app/src/main/kotlin/app/pjb/reactum/ui/library/EditSheet.kt` |
| Disabled-state CTA + status footnote | `app/src/main/kotlin/app/pjb/reactum/ui/onboarding/OnboardingScreen.kt` |