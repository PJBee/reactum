# UI design (Material 3 Expressive)

- Motion comes from tokens, not hand-rolled tweens: pick one scheme at the theme level (`MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())`, or `standard()` for minimal bounce) and animate via `MaterialTheme.motionScheme.defaultSpatialSpec<T>()` (position/size — springs overshoot) and `defaultEffectsSpec<T>()` (color/opacity — no overshoot).
- Use shape tokens (`extraSmall` → `extraLarge`) instead of ad-hoc corner radii; the Expressive shape library adds decorative shapes whose shape-morph (morph on press/select) communicates interaction state.
- Color only via semantic roles and tonal palettes — `on-*` roles guarantee contrast; never static hex values. Dynamic color (Material You) means test the UI under light/dark and the user's standard/medium/high contrast setting.
- Typography: use the Material type scale; use heavier weights/larger sizes/spacing to create hierarchy and guide attention, not decoration everywhere.
- Component hierarchy: Expressive buttons/icon buttons come in XS–XL sizes, toggle/selected shape morph, and grouped containers (standard/connected button groups); segmented buttons are deprecated in Expressive — replace with a connected button group; nav rails are for app-level navigation, not in-page selection. Keep sizes/shapes uniform within a group; vary only for hero moments.
- Accessibility floors: 4.5:1 contrast for small text, 3:1 for large text; keep touch targets ≥48×48dp even when the visual element (icon) is smaller.
- Source: queried via Context7 `/websites/m3_material_io` (m3.material.io).