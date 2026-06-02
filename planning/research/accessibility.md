# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Accessibility Research Notes

## contentDescription for Image-Only UI

- **Functional images (icons, buttons):** Always provide a non-empty `contentDescription` that describes the *purpose*, not the appearance. E.g., "Send message" not "paper airplane icon".
- **Decorative images:** Set `contentDescription = null` (Compose `Icon` default) to exclude from accessibility tree entirely. Do NOT use empty string `""` — `null` hides the element; `""` announces nothing but still exposes it as an empty node.
- **Image + text combos:** If text already describes the image, set image `contentDescription = null` to avoid redundant announcements.
- **Compose `Icon`/`Image`:** `contentDescription` parameter is mandatory at lint level for functional icons; compiler warns if missing. Setting `null` is the idiomatic way to mark decorative.
- **Key source:** [Android Developers — Accessibility in Compose](https://developer.android.com/develop/ui/compose/accessibility), [Compose API Defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)

## TalkBack on a Custom IME

- **IME windows are separate from host app windows.** TalkBack operates on the host app's accessibility tree. The IME's internal UI (key buttons, suggestion strip) is generally *not* exposed to TalkBack unless explicitly implemented via `AccessibilityNodeInfo`.
- **InputMethodService does not automatically expose its UI to accessibility services.** IME developers must manually populate `AccessibilityNodeInfo` for custom views if they want TalkBack announcements.
- **Key considerations for IME accessibility:**
  - Each key/button in the IME should have a `contentDescription` or equivalent semantic property so TalkBack can announce the character/action.
  - The `EditorInfo` passed to `onStartInputView()` conveys the current input type to the IME — this determines what the host field expects but does not itself drive TalkBack behavior.
  - IME suggestion strip items should be accessible (focusable, with descriptions).
  - `InputMethodService` lifecycle: `onCreateInputView()` → `onStartInputView()` → `onDisplayCompletions()`. Accessibility setup should happen in `onCreateInputView()`.
  - For Compose-based IMEs: use `Modifier.semantics { contentDescription = "..." }` on key composables.
- **No dedicated IME accessibility documentation exists** — the general custom view accessibility guidelines apply. IMEs are a special case because they overlay the host app window.
- **Key source:** [Creating an Input Method](https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method), [Make custom views more accessible](https://developer.android.com/guide/topics/ui/accessibility/custom-views)

## Focus Order

- **Compose manages focus via a semantics tree** — each focusable node is a semantics node.
- **`focusable()`:** Makes a composable focusable for keyboard/D-pad input. Does not automatically make it focusable for accessibility (TalkBack).
- **`focusTarget()`:** Low-level modifier that declares a composable as the focus target. Documented as "not recommended" for most use cases; Compose's defaults are usually sufficient.
- **`FocusRequester` + `requestFocus()`:** Programmatically request focus. Must be called *outside* composition (e.g., in `LaunchedEffect` or `DisposableEffect`) to avoid recomposition loops.
- **Focus traversal:** Compose uses declaration order as default. For complex layouts (tabs, lists), use `FocusOrder` modifiers or custom `FocusRequester` refs.
- **Accessibility focus vs. input focus:** TalkBack moves *accessibility focus* independently of keyboard focus. Not all focusable elements are accessibility-focusable by default.
- **`isTraversalGroup` + `traversalIndex`:** Semantic properties to control TalkBack traversal order when Compose's default is insufficient.
- **Key source:** [Focus in Compose](https://developer.android.com/develop/ui/compose/touch-input/focus), [Change focus behavior](https://developer.android.com/develop/ui/compose/touch-input/focus/change-focus-behavior)

## Minimum Touch Targets

- **Standard:** 48dp x 48dp minimum for all interactive elements (Material Design + Android accessibility guidelines).
- **Absolute minimum:** 24dp x 24dp (Compose auto-expands small targets to 48dp invisible region).
- **Compose implementation:**
  - Use `Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)` on small interactive elements.
  - Material components (`Button`, `IconButton`, `Checkbox`, `Switch`) already enforce 48dp minimum.
  - `Modifier.clickable` on a small child is automatically expanded by Compose to a 48dp touch target.
  - For expanding touch area without changing visual size: use `Modifier.mergeDescendants` on an ancestor or make the ancestor `clickable`.
- **Wear OS exception:** 40dp x 40dp allowed on small screens.
- **Google Play pre-launch reports** flag touch targets below 48dp.
- **Key source:** [Touch target size — Google Accessibility Help](https://support.google.com/accessibility/android/answer/7101858), [Make apps more accessible](https://developer.android.com/guide/topics/ui/accessibility/apps)

## Other Accessibility Features (Semantics, Custom Actions, LiveRegion)

- **`semantics {}` block:** The primary API for adding accessibility properties in Compose. Properties include:
  - `contentDescription` — text description for screen readers
  - `role` — element type (`Role.Button`, `Role.Switch`, etc.)
  - `stateDescription` — custom state label (e.g., "Subscribed" vs "On")
  - `onClick(label = "...") { ... }` — custom accessibility action with label
  - `liveRegion = LiveRegionMode.Polite/Assertive` — announces dynamic content changes
  - `heading()` — marks section headings for navigation
  - `customActions` — complex actions (swipe-to-dismiss, drag) exposed to Switch Access
- **`clearAndSetSemantics`:** Clears inherited semantics and sets new ones; use when repurposing a composable's accessibility presentation.
- **`mergeDescendants = true`:** Merges child semantics into parent — groups related elements into one TalkBack node. `clickable` modifier applies this automatically.
- **`onClickLabel`:** Overrides the default "Double-tap to activate" with a context-specific label.
- **`collectionInfo` / `collectionRowInfo`:** For lazy lists, provides TalkBack with item count and current position.
- **Accessibility Scanner** (Android Studio tool) detects missing content descriptions, small touch targets, low contrast.
- **Key source:** [Semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics), [Merging and clearing](https://developer.android.com/develop/ui/compose/accessibility/merging-clearing), [Deque — Compose accessibility](https://www.deque.com/blog/how-jetpack-compose-is-helping-put-accessibility-first-for-android/)
