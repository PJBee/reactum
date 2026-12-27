# Color contrast spec — variant C "Surfaces + accents"

Status: **spec approved by user; implementation gated on this document. Final open question (title weight) resolved 2026-12-25: weight 500 on the emphasized tokens — §11.**
Author of decisions: user (variant C chosen from four mockups; mockup = `tmp/light-theme-preview.html`).
This document stands alone: an implementer needs nothing beyond it, `AGENTS.md`, and `docs/ui-design.md`.

Verification notes (how facts below were checked, 2026-12-25):

- **API facts verified against the resolved `material3` 1.5.0 artifact** (Gradle cache
  `modules-2/.../material3-android/1.5.0/.../material3.aar`, via `unzip` + `javap`, plus one runtime probe that
  instantiated `Typography()` from that jar) **and Context7**, which reconnected mid-task and was used as the
  cross-check the brief asked for: `Typography.*Emphasized` styles ("added in 1.5.0") and
  `ToggleButtonDefaults.colors(containerColor, contentColor, disabled*, checked*)` fields both confirmed there.
  One caution for future workers: an older stale transform of **1.3.1** also sits in the Gradle cache and lacks the
  emphasized styles and the 1.5.0 chip tokens — always verify against the 1.5.0 aar specifically.
- **The brief's claim that emphasized title styles exist in 1.5.0 is CORRECT** (`titleLargeEmphasized`,
  `headlineMediumEmphasized`, … all 15 present; runtime probe: base weight 400, **emphasized weight 500**).
  The mockup drew 700 as an approximation; the user confirmed weight 500 (§4.7, §11).
- Verified 1.5.0 component defaults used below: `FilterChip` flat **unselected** = transparent container +
  `OutlineVariant` border + `onSurfaceVariant` label + `primary` leading icon; **selected** = `secondaryContainer` /
  `onSecondaryContainer` (label and leading icon). `ExtendedFloatingActionButton` = `primaryContainer` /
  `onPrimaryContainer`. Top bars rest on `surface` (as the shipped screenshots show).
- Contrast ratios computed by `tmp/contrast.py` (WCAG 2.x) over the emulator palette captured in
  `tmp/light-theme-preview.html` (light and dark). Emulator values only; real devices derive from the wallpaper,
  so §9 re-checks a second palette.
- The brief's current-state numbers reproduce exactly: page (`surfaceContainerLow`) vs settings card
  (`surfaceContainerHigh`) = **1.11:1** light (1.13 dark); page vs top bar (`surface`) = **1.05:1**; page vs banner
  (`surfaceContainer`) = **1.05:1**; card vs unselected settings toggle (`secondaryContainer`) = **1.05:1**.
- Two findings beyond the brief: (a) in 1.5.0 a selected *smart* chip tints its sparkle icon
  `onSecondaryContainer` while its label is `onTertiaryContainer` — a mismatch §4.5 resolves; (b) the 1.5.0
  unselected chip border (`OutlineVariant`) is only 1.93:1 against today's page — under the 3:1 control-boundary
  floor *before* any variant-C change; §4.10 fixes it with an explicit border role.

## 1. Problem, goal, non-goals

**Problem.** In light mode neighboring surfaces are nearly the same tone: page vs settings card 1.11:1, page vs top
bar / page vs banner / card vs unselected toggle 1.05:1. The UI reads as one washed-out sheet; grouped surfaces do
not separate.

**Goal.** Variant C ("Surfaces + accents"): move the page up one tonal step to `surfaceContainer`, lift cards to
`surfaceBright`, keep the top bar seamless with the page, and use accent color (`primary`, `primaryContainer`,
`tertiary` — see the §4.3 override: smart accents moved back to `primary`) plus emphasized type for the elements
that carry emphasis (selected chips, import FAB, banner, section
labels, screen titles). Same role mapping in dark mode. Keep dynamic color and semantic roles only.

**Non-goals.** Accent color picker / custom palettes / theme settings; layout or motion redesign; the known
`KeyboardPanel` bug where the preview picks light/dark from the system instead of the app's Theme setting (related
issue and test limitation, §11, not fixed here); no new scroll behaviors; no copy/layout/navigation changes.

## 2. Role mapping

"States" lists non-default states the row must keep correct (focus, selected, disabled, scrolled).

| Element | File | Current role | New role | Content role | States |
|---|---|---|---|---|---|
| Page canvas | `ui/library/LibraryScreen.kt`, `ui/settings/SettingsScreen.kt`, `ui/tags/TagManagerScreen.kt`, `ui/debug/KeyboardTestScreen.kt` | `surfaceContainerLow` | `surfaceContainer` | `onSurface` | none |
| Top bars (small: library, keyboard-test; large: settings, tags) | same four files | `surface` (component default) | `surfaceContainer` (explicit `containerColor`; seamless with page) | title `onSurface`; icons `onSurfaceVariant` | none (no scroll behavior today — §4.8) |
| Screen titles | same four files | regular weight (`titleLarge` small bars / `headlineMedium` large bars' expanded title, 400) | **emphasized** versions: `titleLargeEmphasized` / `headlineMediumEmphasized` (weight 500, user-confirmed; exist in 1.5.0) | `onSurface` | none |
| Settings cards (rows + About card) | `ui/settings/SettingsScreen.kt` | `surfaceContainerHigh` | `surfaceBright` | `onSurface` headline, `onSurfaceVariant` supporting | none |
| Settings section labels | `ui/settings/SettingsScreen.kt` | `onSurfaceVariant` | `primary` | — | none |
| Import-mode (share-mode) dialog surface | `ui/settings/SettingsScreen.kt` | morph `surfaceContainerHigh` → `surfaceContainerHighest` | morph `surfaceBright` → `surfaceContainerHigh` (both ends together) | `onSurface` | open/dismiss morph |
| Unselected settings toggles | `ui/settings/SettingsScreen.kt` | `secondaryContainer` / `onSecondaryContainer` (via `ToggleButtonDefaults.colors`) | **unchanged** | — | checked keeps default primary fill |
| Enable-keyboard banner | `ui/library/EnableKeyboardBanner.kt` | `surfaceContainer`, text default | `primaryContainer`; text `onPrimaryContainer` | CTA `Button` stays default primary fill / `onPrimary` label | none |
| Library search field | `ui/library/LibraryScreen.kt` | `OutlinedTextField`, 4dp corners, floating label | **filled pill**: `surfaceBright` container, `CircleShape`, no outline/underline; placeholder + leading search icon (§4.6) | entered text `onSurface`; placeholder/icon/clear `onSurfaceVariant`; focus 2dp `primary` border | empty / focused / filled / (disabled unused) |
| Selected ordinary tag chip | `ui/components/TagChipRow.kt`, `keyboard-ui/.../KeyboardPanel.kt`, `ui/library/ImageEditorSheet.kt` | 1.5.0 default `secondaryContainer` / `onSecondaryContainer` | `primary` / `onPrimary` (selected leading icon `onPrimary` too) | unselected per next row | selected |
| Unselected tag chip | same three files | 1.5.0 default: transparent container, `OutlineVariant` border, `onSurfaceVariant` label (`primary` leading icon on smart chips) | same defaults **except border → `outline`** (§4.10: default border 1.83:1 vs the new page, under the 3:1 control floor) | label `onSurfaceVariant` | focus keeps default focus outline |
| Selected smart tag chip | `ui/components/TagChipRow.kt`, `keyboard-ui/.../KeyboardPanel.kt` | `tertiaryContainer` / `onTertiaryContainer`, icon `onSecondaryContainer` (mismatch) | `primary` / `onPrimary`, **icon `onPrimary`** (2026-12-27 override: no tertiary tint; sparkle icon is the smart identity) | unselected per row above | selected |
| Import floating button | `ui/library/LibraryScreen.kt` | default `primaryContainer` / `onPrimaryContainer` | `primary` / `onPrimary` | — | none |
| Tag manager cards | `ui/tags/TagManagerScreen.kt` | `surfaceContainer` | `surfaceBright` | `onSurface` | none |
| Tag manager section labels | `ui/tags/TagManagerScreen.kt` | `onSurfaceVariant` | `primary` | — | none |
| Tag manager smart rows | `ui/tags/TagManagerScreen.kt` | `tertiaryContainer` / `onTertiaryContainer` | `primaryContainer` / `onPrimaryContainer` (2026-12-27 override) | — | none |
| Keyboard-test field container | `ui/debug/KeyboardTestScreen.kt` | `surfaceContainer` | `surfaceBright` | `onSurface` | none |
| Preview drawer panel + handle | `ui/preview/HandleBar.kt`, `ui/preview/PreviewSheet.kt`, `keyboard-ui/.../KeyboardPanel.kt` | `surfaceContainer` | **unchanged** (`surfaceContainer`) — now equal to the page; silhouette carried by the existing continuous `onSurfaceVariant` handle line (§4.1) | chevron/line `onSurfaceVariant` | collapsed / mid-drag / expanded |
| Real keyboard panel | `keyboard-ui/.../KeyboardPanel.kt` | `surfaceContainer` | **unchanged** | — | — |
| Editor-sheet chips | `ui/library/ImageEditorSheet.kt` | defaults (selected `secondaryContainer`) | same selected override as library chips (`primary`/`onPrimary`) + border override; **text fields unchanged** | — | selected / disabled (read mode) |
| Editor sheet container | `ui/library/ImageEditorSheet.kt` | `ModalBottomSheet` default (`surfaceContainerLow`) | **unchanged** | — | — |
| Skeleton cells | `ui/components/SkeletonGrid.kt`, `keyboard-ui/.../KeyboardPanel.kt` | `surfaceVariant` @ 50% alpha | **unchanged** (decorative placeholder, ~1.05:1 vs page — decorative, accepted) | — | — |
| Selection badge, GIF badge, selection toolbar, confirm dialogs, snackbar | library/settings | as today | **unchanged** | — | — |

Unchanged list from the brief, confirmed in code: filled buttons, selected and unselected settings toggles,
supporting text, layout, copy, navigation, motion. Dynamic color stays (`ui/theme/Theme.kt` untouched except the
§4.9 system-bar hardening, which is theme XML, not roles). No hex in UI code: every row above is a semantic role.

## 3. Per-screen notes

**Library** (`LibraryScreen.kt`, `EnableKeyboardBanner.kt`, `components/TagChipRow.kt`, `SkeletonGrid.kt`).
Empty state: hero + import CTA on the `surfaceContainer` page; banner (when IME disabled) is a `primaryContainer`
band with `onPrimaryContainer` copy and the default primary CTA button. Populated: grid on page color; search pill
`surfaceBright`; chip row; selected chips `primary` (smart included, 2026-12-27 override) with matching icons. Selected (multi-select): toolbar
text and badges unchanged; per-cell check badge already `primary`/`onPrimary` (non-color signal kept).
Drawer-open: panel and handle stay `surfaceContainer`, so they blend with the page by design; the continuous
`onSurfaceVariant` line and the tab silhouette remain the only edge — accepted (§4.1). Scrolled: no scroll
behavior exists; the grid scrolls inside the page, top bar static.

**Settings** (`SettingsScreen.kt`). Page `surfaceContainer`, large top bar same color, emphasized title. Cards
`surfaceBright` with 2dp page-colored gaps and the connected-group corner logic **unchanged**; section labels
`primary` on the page. Unselected toggles `secondaryContainer` on `surfaceBright` cards: 1.22:1 in light — a
decorative step like page-vs-card, and *better* than today's 1.05:1; the toggle's own fill/label still carry the
state (checked = primary fill). Import-mode dialog: morph starts at `surfaceBright` (equals the card it grows
from, so no flash) and settles at `surfaceContainerHigh`; in dark the dialog ends *darker* than its start
(`#1d1f26` vs `#292c34`) — an intentional tonal settle; text ≥ 11:1 at both ends.

**Tag manager** (`TagManagerScreen.kt`) — not in the mockup; extended to C: page + top bar `surfaceContainer`,
emphasized title, cards `surfaceBright`, section label `primary`. Smart rows use
`primaryContainer`/`onPrimaryContainer` (2026-12-27 override; the "Smart" section label is gone). Rename `OutlinedTextField`s stay outlined on
`surfaceBright` cards (their outline/label contrast is unchanged and adequate).

**Keyboard test** (`KeyboardTestScreen.kt`) — not in the mockup; page + top bar `surfaceContainer`, emphasized
title, field container `surfaceBright` so the drop target reads on the page. Status rows unchanged.

**Preview / keyboard** (`preview/HandleBar.kt`, `preview/PreviewSheet.kt`, `preview/PreviewPanel.kt`,
`keyboard-ui/.../KeyboardPanel.kt`). Panel + handle `surfaceContainer`, handle line `onSurfaceVariant`,
unchanged; they now match the page exactly. Chips inside the panel get the same selected overrides as the library
chips (§4.4), so preview and library agree — and the **real keyboard changes too** (stated plainly in §4.4).

**Editor sheet** (`ImageEditorSheet.kt`). Sheet container unchanged. Chips: selected override and border override
apply (same element class as library chips); read-mode disabled chips keep defaults. Text fields unchanged (the
filled look is reserved for the library search only).

## 4. Decisions on the nine problems (plus the border finding)

1. **Preview drawer blends into the page.** *Keep* `surfaceContainer` on panel and handle and rely on the existing
   continuous `onSurfaceVariant` handle line + tab silhouette. Reason: the real keyboard's background must not
   change (the same composable draws both), and the line already draws the shape at 5.46:1 (light) / 5.74:1 (dark)
   against the surface. Panel and handle read the same role from the same theme, so they cannot drift. No code
   change; verify only.
2. **Import-mode dialog flash.** Both morph ends change together: start `surfaceBright` (equals the new card, so
   the first frame is invisible), end `surfaceContainerHigh` (user's default). Dark checked: start `#292c34`, end
   `#1d1f26`; text ≥ 11:1 at both ends. Scrim and crossfade timing untouched.
3. **Smart tags.** ~~Selected smart chips become `tertiary` / `onTertiary`~~ **OVERRIDDEN 2026-12-27 (user):**
   no tertiary tint anywhere — selected smart chips use `primary` / `onPrimary` like ordinary chips, and the smart
   identity is the sparkle icon alone. Smart rows in the tag manager move from `tertiaryContainer` to
   `primaryContainer` / `onPrimaryContainer` (same contrast pair as the banner, §5: 6.06 / 6.07 — still passes).
   The tag manager's inert "Smart" section label was removed the same day.
4. **Keyboard chips.** Same selected colors as the library chips: `primary`/`onPrimary` for ALL selected chips,
   smart included (per the 2026-12-27 override above). **This changes the real keyboard**, not just the in-app
   preview — both draw `KeyboardPanel`. Accepted: preview and keyboard must agree, and the real keyboard's chip
   row sits on its own `surfaceContainer` panel where the fills read ≥ 5.5:1 against it.
5. **Chip icons.** Selected smart chips: leading sparkle icon tinted `onPrimary` alongside the container/label
   (was `onTertiary` before the override). Selected ordinary chips: `onPrimary`. This also fixes the 1.5.0
   mismatch where a selected smart chip's icon was `onSecondaryContainer` on a `tertiaryContainer` fill.
   Unselected smart icon stays the 1.5.0 default `primary` (5.5:1 vs the new page — passes).
6. **Search label.** Pill + floating label don't mix: use **placeholder** (existing `search_hint` string) plus a
   leading search icon. States: *empty* — placeholder + icon in `onSurfaceVariant` on `surfaceBright`; *focused* —
   same fill plus a 2dp `primary` border around the pill (the only focus signal besides the caret; no outline or
   underline at rest or on focus; border ≥ 3:1 against both pill and page, §5); *filled* — text `onSurface`, clear
   button `onSurfaceVariant`, placeholder gone; the accessible name "Search" is kept for TalkBack via a persistent
   semantics hint on the field; *disabled* — unused today; if ever added, M3 filled-disabled defaults. Kept
   as-is: `search-field` test tag, `clear_search` description, 300ms debounce, single-line, geometry
   (`searchFieldSitsBelowTopAppBar` test).
7. **Title weight.** The emphasized styles exist in 1.5.0 (verified against the artifact and Context7): use
   `titleLargeEmphasized` for small bars and `headlineMediumEmphasized` for the large bars' expanded title.
   **Actual weight is 500**, not the mockup's 700 (runtime probe of the 1.5.0 `Typography`). Adopt the token; the
   user has **confirmed weight 500** on the emphasized tokens (2026-12-25), and the 700 `copy(fontWeight = Bold)`
   deviation is explicitly NOT taken — the mockup's 700 was an approximation (§11).
   The collapsed large state is unreachable today (no scroll behavior wired, §4.8); if one is ever added, the same
   emphasized style applies to the collapsed `titleLarge` row.
8. **Top bar on scroll.** Resting color `surfaceContainer` on every bar. No bar has a scroll behavior today
   (verified: no `scrollBehavior` argument anywhere; settings/tags scroll their content past an unpinned bar).
   Do not add one. M3's default small-bar scrolled color is `surfaceContainer` — the same role as the new resting
   color — so even a future scroll behavior would keep the bar seamless.
9. **System bars / white band.** Cause from code: `Theme.Reactum` inherits `android:Theme.Material.Light/NoActionBar`,
   whose window and system-bar colors are opaque white; the app relies on runtime `enableEdgeToEdge()`
   (`MainActivity`) plus the appearance flags in `Theme.kt` to make bars transparent. Gesture nav shows no band;
   the 3-button screenshot's band is the opaque bar/window background (the captured screenshot also predates the
   current connected-card layout, so it may predate edge-to-edge entirely). Decision: **include** a small
   theme-XML hardening in this work — set `android:statusBarColor` / `android:navigationBarColor` transparent and
   `android:windowDrawsSystemBarBackgrounds` true in both `values/themes.xml` and `values-night/themes.xml`
   (no hex), keeping the runtime appearance logic. If a current build still shows a band under 3-button nav on a
   real device, that is the system bar's own surface and is escalated, not papered over.
   - **RESOLVED 2026-12-27 (residual case escalated, then fixed).** The theme XML above was not the cause: the
     band is `enableEdgeToEdge()`'s default 3-button navigation-bar protection scrim — androidx.activity
     `SystemBarStyle.auto()` installs `#E6FFFFFF` (light) / `#801B1B1B` (dark) as the bar color plus
     `setNavigationBarContrastEnforced(true)`, painting an opaque band over the page canvas (verified on
     emulator-5554, API 36: bottom rows `#FEFCFC` light / near-black dark, page `#F1E5E2` / `#292929` stopping
     ~144 px above the bottom edge = the nav-bar inset frame). Fix: `enableEdgeToEdge(navigationBarStyle =
     SystemBarStyle.dark(Color.TRANSPARENT))` in `MainActivity` — transparent scrim in both night modes and
     contrast enforcement off; per-theme glyph appearance still comes from `Theme.kt`'s appearance flags.
     Verified all 8 mode×theme×screen combos (library + settings, light/dark, 3-button/gestural): bottom-row
     pixels equal the page role hex; nav glyphs overlay the surface.
10. **Unselected chip border (found during verification, not in the brief).** The 1.5.0 flat chip's unselected
    border is `OutlineVariant` — 1.93:1 against today's page and 1.83:1 against the new page, under the 3:1
    control-boundary floor, so unselected chips are already near-invisible outlines. Fix in this work: set the
    unselected border color explicitly to `outline` (3.67:1 light / 3.83:1 dark vs the new page) on all chip rows.
    This is a control-visibility fix, not a restyle; everything else about unselected chips stays at defaults.

## 5. Contrast table (emulator palette; `tmp/contrast.py`)

Needed: text 4.5:1 (3:1 large), non-text/control 3:1. "decor" = accepted decorative difference, not a threshold.

| Pairing | Light | Dark | Need | Verdict |
|---|---|---|---|---|
| page vs top bar (seam) | 1.00 | 1.00 | decor | intended seamless |
| page vs card | 1.10 | 1.26 | decor | intended (brief accepts ~1.10) |
| card vs `onSurface` text | 12.13 | 11.15 | 4.5 | pass |
| card vs `onSurfaceVariant` supporting | 6.03 | 4.56 | 4.5 | pass (dark tight — §11) |
| banner `onPrimaryContainer` on `primaryContainer` | 6.06 | 6.07 | 4.5 | pass |
| banner CTA `primary` fill vs banner `primaryContainer` | 3.98 | 4.57 | 3 | pass |
| search pill text `onSurface` / placeholder `onSurfaceVariant` | 12.13 / 6.03 | 11.15 / 4.56 | 4.5 | pass |
| search focus border `primary` vs pill / vs page | 6.07 / 5.50 | 8.21 / 10.33 | 3 | pass |
| selected chip `onPrimary` on `primary` | 6.06 | 6.13 | 4.5 | pass |
| selected chip `primary` fill vs page | 5.50 | 10.33 | 3 | pass |
| selected smart chip `onPrimary` on `primary` (label+icon; 2026-12-27 override — same pair as the selected ordinary chip row above) | 6.06 | 6.13 | 4.5 / 3 | pass |
| unselected chip label `onSurfaceVariant` on page (transparent container) | 5.46 | 5.74 | 4.5 | pass |
| unselected chip border: 1.5.0 default `outlineVariant` vs page | 1.83 | 1.92 | 3 | **fail — pre-existing; §4.10 fixes** |
| unselected chip border after §4.10 (`outline`) vs page | 3.67 | 3.83 | 3 | pass |
| unselected smart icon `primary` vs page | 5.50 | 10.33 | 3 | pass |
| FAB `onPrimary` on `primary`; FAB vs page | 6.06 / 5.50 | 6.13 / 10.33 | 4.5 / 3 | pass |
| section label `primary` vs page | 5.50 | 10.33 | 4.5 | pass |
| dialog start `surfaceBright` / end `surfaceContainerHigh` vs `onSurface` | 12.13 / 10.41 | 11.15 / 13.14 | 4.5 | pass |
| unselected toggle `onSecondaryContainer` on `secondaryContainer` (unchanged) | 6.12 | 6.08 | 4.5 | pass |
| toggle fill vs card (decorative) | 1.22 | 1.25 | decor | improved from 1.05 |
| tag-manager card vs `onSurface` | 12.13 | 11.15 | 4.5 | pass |
| tag-manager smart row `onPrimaryContainer` on `primaryContainer` (2026-12-27 override; same pair as the banner row) | 6.06 | 6.07 | 4.5 | pass |
| keyboard panel / drawer line `onSurfaceVariant` on `surfaceContainer` | 5.46 | 5.74 | 4.5 / 3 | pass |
| emphasized title `onSurface` on page | 10.98 | 14.03 | 4.5 (large 3) | pass |
| skeleton cell vs page | 1.05 | 1.06 | decor | unchanged placeholder |

Current-state verification rows: page-vs-card 1.11, page-vs-topbar 1.05, page-vs-banner 1.05, card-vs-toggle 1.05
(light) — the brief's numbers reproduce. No settled decision misses a required threshold; the single failing row is
the pre-existing unselected-chip border, fixed by §4.10. (Historical: `tertiaryContainer` hex was not in the
captured palette and two rows approximated it; the 2026-12-27 smart override removed both tertiary rows.)

## 6. Accessibility

- **Focus:** search field focus = 2dp `primary` border (≥ 3:1 against pill and page); chips keep M3 focus outline;
  toggles/buttons keep component focus indicators. No focus state depends on color alone.
- **Touch targets:** unchanged — 48dp floors already in place (`minimumInteractiveComponentSize`, 72dp rows,
  48dp handle row). The pill keeps the same height class as the old outlined field.
- **Large text:** emphasized titles are large text; 3:1 needed, actual 10.98/14.03.
- **Screen-reader names:** search keeps `search-field` tag and gains a persistent "Search" hint name when filled;
  clear button keeps `clear_search`; smart sparkle stays decorative (`contentDescription = null`) with the chip
  label carrying meaning; selection badge keeps its `cell_selected` description; banner CTA and FAB keep labels.
- **No meaning by color alone:** chip selection differs in shape as well as hue — unselected = visible outline
  (≥ 3:1 after §4.10) with transparent fill, selected = solid accent fill; settings selection keeps the checked
  toggle's primary fill; multi-select keeps the per-cell check badge; seed toggle keeps filled-vs-outlined icon
  shape.

## 7. Implementation steps (small, independently verifiable)

1. **Page + top bars + titles** — `LibraryScreen.kt`, `SettingsScreen.kt`, `TagManagerScreen.kt`,
   `KeyboardTestScreen.kt`: canvas role → `surfaceContainer`; explicit top-bar `containerColor` same role; titles
   → `titleLargeEmphasized` / `headlineMediumEmphasized`. Verify: `./gradlew ktlintFormat && ./gradlew detekt
   ktlintCheck`; screenshots of all four screens light/dark; drawer/panel/handle roles visibly unchanged (§4.1).
2. **Settings cards, labels, dialog** — `SettingsScreen.kt`: card `surfaceBright`; `SectionHeader` → `primary`;
   dialog morph ends `surfaceBright` → `surfaceContainerHigh`. Verify: settings screenshot + open the import-mode
   dialog (no flash at morph start).
3. **Banner** — `EnableKeyboardBanner.kt`: `primaryContainer` + `onPrimaryContainer`. Verify: library with IME
   disabled, light/dark.
4. **Search pill** — `LibraryScreen.kt` `SearchField`: filled `surfaceBright` `CircleShape`, placeholder + leading
   icon, focus border, semantics hint; keep test tag/debounce/clear. Verify: `LibraryScreenTest`
   (`typingSearchFiltersByName`, `searchFieldSitsBelowTopAppBar`) still green; manual TalkBack pass on name.
5. **Chips** — `TagChipRow.kt`, `KeyboardPanel.kt`, `ImageEditorSheet.kt`: selected chips `primary`/`onPrimary`
   (+icon) for ordinary AND smart (2026-12-27 override), unselected border → `outline` (§4.10).
   Verify: chip tests green; library + preview + real keyboard screenshots.
6. **FAB** — `LibraryScreen.kt`: `primary`/`onPrimary`. Verify: library screenshot light/dark.
7. **Tag manager + keyboard test extension** — `TagManagerScreen.kt` (cards `surfaceBright`, label `primary`),
   `KeyboardTestScreen.kt` (field container `surfaceBright`). Verify: screenshots.
8. **System-bar hardening** — `res/values/themes.xml`, `res/values-night/themes.xml` (§4.9). Verify: install,
   gesture + 3-button nav, light + dark; band gone or escalated.
9. **Docs + comments** — §10. Verify: `./gradlew build` green at the boundary.

Each step is independently screenshot- and test-verifiable; steps 1–8 touch only the named files.

## 8. Tests

Existing at risk (all behavior/geometry, **no color assertions exist anywhere** — checked): `LibraryScreenTest`
(`typingSearchFiltersByName`, `searchFieldSitsBelowTopAppBar`, `smartChipShowsSparkleIconAndManualChipDoesNot`,
selection-badge test), `SettingsScreenTest`, `TagManagerTest`, `PreviewPanelTest`, `ImageEditorSheetTest`. The pill
must keep its geometry contract (top below the app bar title); the sparkle icon must stay inside the chip node.

New tests: none for color (the repo asserts semantics, not pixels; a color assert would pin the palette and break
on the second wallpaper). The TalkBack check of the persistent "Search" name is a manual item in §9 instead.

Commands (from `AGENTS.md`): `./gradlew build`; `./gradlew ktlintFormat` then `./gradlew detekt ktlintCheck`;
UI split run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pjb.reactum.ui.NavigationTest,app.pjb.reactum.ui.import.ShareReceiveTest,app.pjb.reactum.ui.library.LibraryRecreateTest,app.pjb.reactum.ui.library.ReorderTest,app.pjb.reactum.ui.library.LibraryScreenTest,app.pjb.reactum.ui.library.ImageEditorSheetTest,app.pjb.reactum.ui.preview.PreviewPanelTest,app.pjb.reactum.ui.settings.SettingsScreenTest,app.pjb.reactum.ui.tags.TagManagerTest`
(keep the system IME default for these runs); full boundary: `./gradlew :app:connectedDebugAndroidTest` and
`./gradlew :keyboard:connectedDebugAndroidTest` (the chip change touches `:keyboard-ui`, consumed by both).

## 9. Visual acceptance checklist

Every affected screen, light **and** dark: library (empty, populated, banner-on, multi-select, drawer collapsed /
mid-drag / expanded), settings (top + bottom, dialog open + mid-morph), tag manager (smart + manual sections),
keyboard test, image editor sheet (read + edit), the **real keyboard** (chips selected ordinary/smart), preview vs
library agreement. Plus: a second wallpaper palette (dynamic color resolves differently); system contrast
standard/medium/high; large font scale (titles must not clip); 3-button and gesture nav; dark mode of the dialog
morph. Reject any screen where a settled row from §2 is not visibly applied.

## 10. Documentation changes (with the implementation, not this task)

- `docs/ui-design.md`: §2 scaffold row — canvas tint is now `surfaceContainer` (not `surfaceContainerLow`);
  settings-card row — cards are `surfaceBright`; search row — filled `surfaceBright` pill with placeholder +
  leading icon, focus border, no outline; §5 — record the variant-C mapping and the "accent + emphasized type for
  emphasis" rule.
- Code comments that describe old colors: `LibraryScreen.kt` Scaffold "tinted canvas" comment,
  `KeyboardPanel.kt` "one tonal step above the app canvas (surfaceContainerLow)" comment,
  `EnableKeyboardBanner.kt` "tonal band" comment, `SettingsScreen.kt` card/comment blocks, `TagChipRow.kt`
  "deeper tertiary tint" doc. Update wording, keep the geometry comments.
- No `TODO.md` / `IDEAS.md` change for the spec itself; the accent-color-picker idea stays deferred in `IDEAS.md`.

## 11. Risks and resolved questions

- **RESOLVED (2026-12-25, user decision):** title weight. The 1.5.0 emphasized tokens are weight **500**; the
  mockup drew **700** as an approximation. The user **confirmed weight 500** on the emphasized tokens
  (`titleLargeEmphasized` / `headlineMediumEmphasized`) — the semantic token, matching M3, applied uniformly in
  both modes. The 700 `copy(fontWeight = Bold)` deviation is explicitly NOT taken. No open questions remain.
- **Dark supporting text is tight:** `onSurfaceVariant` on `surfaceBright` = 4.56:1 in dark (light 6.03). A
  different wallpaper could drop it under 4.5. Mitigation already in the design: card *headlines* use `onSurface`;
  if a palette fails, raise supporting text rather than change the settled card role.
- **3-button band — RESOLVED (2026-12-27):** the band reproduced on a current build; the residual case was the
  mechanism. `enableEdgeToEdge()`'s default navigation style installs a 3-button protection scrim
  (`#E6FFFFFF` light / `#801B1B1B` dark + contrast enforcement) over the page canvas. Fixed in `MainActivity`
  with `navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)`; verified light/dark × 3-button/gestural ×
  library/settings on emulator-5554 (bottom-row pixels = page role hex). See §4.9.
- **Real keyboard changes** (§4.4) — the only settled row that alters a surface outside the companion app; called
  out again so it is never a surprise.
- **Unselected chip border** (§4.10) is a small scope addition beyond the brief's table, justified by a measured
  3:1 floor miss; everything else about unselected chips stays at component defaults.
- **Related known bug — FIXED (mvp-report gap 4, 2026-12-26):** `KeyboardPanel` now takes a `darkTheme` flag
  resolved from the app's ThemeMode setting (IME service via the provider settings query; app preview via
  `SettingsRepository`); `null` still follows the system. Preview and IME honor Light/Dark selection.