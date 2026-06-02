# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Material 3 Design — Research Notes

## Versions

- `androidx.compose.material3:material3` **1.5.0-alpha19** (May 06, 2026) — latest, still in alpha
- Stable line: **1.4.x** is the latest stable (from versions.md)
- `material3-adaptive-navigation-suite` graduated to stable
- `material3-common` 1.0.0-alpha01 (April 2024) — themeless components (TonalPalette, icon, touch target size)

## Dynamic Color (Material You)

- Available on **Android 12+ (API 31+)** only
- Use `dynamicLightColorScheme(LocalContext.current)` / `dynamicDarkColorScheme(LocalContext.current)`
- Fallback: custom `lightColorScheme(...)` / `darkColorScheme(...)` with brand colors
- Color scheme based on 5 key colors, each with 13 tones from tonal palettes
- Three color source types: user-generated (wallpaper), content-based (album covers), or multiple
- All tonal palettes designed to meet accessibility contrast ratios by default
- Elevation uses tonal color overlays in dark themes (primary color slot)

## Material 3 Expressive

- "Next evolution of Material Design" — expansion of M3 with updated theming, components, motion, typography
- Complements Android 16 visual style
- `materialExpressTheme`, `expressiveLightColorScheme`, `expressiveDarkColorScheme` — **graduated to stable** in 1.5.0-alpha18
- New `@Material3ExpressiveApi` annotation — does NOT require `@OptIn`
- Expressive button APIs graduated to stable (1.5.0-alpha19)
- Expressive list items available with interactions and segmented styling (1.5.0-alpha11)
- Expressive menu APIs graduated to stable (1.5.0-alpha19): toggleable/selectable menu items, menu groups, cascading submenus via `DropdownMenuPopupPositionProviders`
- `MaterialTheme` refactored to use single `CompositionLocal` (`MaterialTheme.LocalMaterialTheme`) (1.5.0-alpha15)
- Motion scheme graduated from experimental (1.5.0-alpha15)

## FilterChip

- **Stable** (not experimental) in 1.5.x
- Overloads with shape morphing added (1.5.0-alpha18)
- `horizontalSpacing` parameter removed, replaced by `horizontalArrangement` (1.5.0-alpha15)
- `FilterChipDefaults` provides `HorizontalSpacing` and `ContentPadding` defaults
- Secondary key color used for less prominent components like filter chips
- `ElevatedFilterChip` also available with same API changes
- `InputChip` added alongside FilterChip with similar API

## SegmentedButton / Segmented Buttons

- Segmented menu paddings optimized for precision pointer (1.5.0-alpha16)
- `DropdownMenuItemTrailingLabel` added for segmented menus (1.5.0-alpha16)
- No specific `SegmentedButton` composable in Compose M3 — use `FilterChip` or `ToggleButtons` for segmented behavior
- `ToggleButtons` promoted to stable (1.5.0-alpha19)

## Top App Bar Variants

- `TopAppBarScrollBehavior` and associated methods **promoted to stable** (1.5.0-alpha17)
- `TopAppBarDefaults.pinnedScrollBehavior()`, `enterAlwaysScrollBehavior()` — stable
- `isAtTop` renamed to `isAtStart` (1.5.0-alpha16)
- Overloads accept `isAtTopState` parameter for custom detection (1.5.0-alpha15)
- `TopAppBarDefaults` scroll behaviors support `lazyListState`, `scrollState`, `reverseScrolling` (1.5.0-alpha12)
- Variants: `TopAppBar`, `SmallTopAppBar`, `MediumTopAppBar`, `LargeTopAppBar`, `CenterAlignedTopAppBar`

## Experimental APIs (still require opt-in)

- `@ExperimentalMaterial3Api` — still needed for some M3 composables
- `MaterialShapes` and `LoadingIndicator` — **reverted** to experimental (1.5.0-alpha19)
- Scaffold order APIs — moved back to experimental (1.5.0-alpha19)
- `RippleThemeConfiguration` / `LocalRippleThemeConfiguration` — **graduated to stable** (1.5.0-alpha18)
- Inset focus ring support via opt-in API (1.5.0-alpha18)

## Key Defaults Pattern

- All M3 components use `*Defaults` objects for customization (e.g., `FilterChipDefaults`, `CardDefaults`, `ButtonDefaults`)
- Each provides `colors()` and `elevation()` (or equivalent) functions returning customizable interfaces
- `MaterialTheme.colorScheme` and `MaterialTheme.typography` accessed via composition

## Sources

- https://developer.android.com/develop/ui/compose/designsystems/material3
- https://developer.android.com/jetpack/androidx/releases/compose-material3
- https://m3.material.io/styles/color/dynamic-color/overview
- https://m3.material.io/
