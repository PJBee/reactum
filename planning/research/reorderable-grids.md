# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Step 15: `sh.calvin.reorderable` — LazyVerticalGrid Research

## Library Overview
- **Maven group**: `sh.calvin.reorderable` / artifact: `reorderable`
- **Current version**: v3.1.0 (Apr 2025) — added macOS native support
- **Repo**: https://github.com/Calvin-LL/Reorderable
- **Stars**: ~1.2k, actively maintained
- Supports: LazyColumn, LazyRow, LazyVerticalGrid, LazyHorizontalGrid, LazyVerticalStaggeredGrid, LazyHorizontalStaggeredGrid, Column, Row

---

## `rememberReorderableLazyGridState`

```kotlin
@Composable
fun rememberReorderableLazyGridState(
    lazyGridState: LazyGridState,
    scrollThresholdPadding: PaddingValues = PaddingValues(0.dp),
    scrollThreshold: Dp = ReorderableLazyCollectionDefaults.ScrollThreshold,
    scroller: Scroller = rememberScroller(...),
    scrollMoveMode: ScrollMoveMode = ScrollMoveMode.SWAP,
    onMove: suspend CoroutineScope.(from: LazyGridItemInfo, to: LazyGridItemInfo) -> Unit,
): ReorderableLazyGridState
```

- **`lazyGridState`**: The `LazyGridState` from `rememberLazyGridState()`
- **`scrollThreshold`**: Distance from grid edges that triggers auto-scroll during drag (default: library-defined)
- **`scrollThresholdPadding`**: Extra padding added to scroll threshold — useful when grid is under nav/notification bars
- **`scroller`**: Custom `Scroller` via `rememberScroller(scrollableState, pixelAmountProvider)` — default uses viewport size multiplier
- **`scrollMoveMode`** (v3.0.0+):
  - `ScrollMoveMode.SWAP` (default): items swap positions during auto-scroll
  - `ScrollMoveMode.INSERT`: `onMove` called with item below dragging item (old v2.x behavior)
- **`onMove`**: Suspend function called on reorder; receives `LazyGridItemInfo` (has `index`, `key`, `offset`, `size`). Must complete before returning.

---

## `ReorderableItem`

```kotlin
@Composable
fun LazyGridItemScope.ReorderableItem(
    state: ReorderableLazyGridState,
    key: Any,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    animateItemModifier: Modifier = Modifier.animateItem(),
    content: @Composable ReorderableCollectionItemScope.(isDragging: Boolean) -> Unit,
)
```

- **`key`**: Must match the key used in `items()` call
- **`enabled`**: Controls whether item can be dragged; if `false`, it won't move for other items
- **`animateItemModifier`**: Applied to non-dragging items; default is `Modifier.animateItem()` (Compose 1.7+)
- **`isDragging`**: Boolean param to `content` — apply elevation, scale, alpha changes
- Library applies `zIndex(1f)` + `graphicsLayer { translationX/Y }` to dragging item automatically

---

## Drag Initiation: Handle vs. Long-Press

Two modes, mutually exclusive per item:

### Drag handle (immediate drag on touch down)
```kotlin
IconButton(modifier = Modifier.draggableHandle(), onClick = {})
```
- `Modifier.draggableHandle()` — drag starts immediately on touch down on the handle
- Only usable inside `ReorderableItem` scope
- Emits `DragInteraction.Start/Stop/Cancel` to `MutableInteractionSource` for M3 Card compatibility

### Long-press drag
```kotlin
Text(modifier = Modifier.detectReorderAfterLongPress(state))
```
- `Modifier.detectReorderAfterLongPress(state)` — drag starts after long-press gesture
- `Modifier.detectReorder(state)` — drag starts on any drag gesture (no long-press required)
- Can be applied to any child composable inside the item

### Custom drag gesture detector (v2.5.0+)
```kotlin
Modifier.draggableHandle(dragGestureDetector = DragGestureDetector.LongPress)
```
- `DragGestureDetector.Press` (default) vs `DragGestureDetector.LongPress`
- Allows mixing handle-style API with long-press behavior

### Material3 Card compatibility
```kotlin
val interactionSource = remember { MutableInteractionSource() }
Card(interactionSource = interactionSource) {
    IconButton(modifier = Modifier.draggableHandle(interactionSource = interactionSource)) {}
}
```

---

## Haptics Integration

The library does **not** include built-in haptics. Integrate via `LocalHapticFeedback`:

```kotlin
val hapticFeedback = LocalHapticFeedback.current
val state = rememberReorderableLazyGridState(lazyGridState) { from, to ->
    list = list.toMutableList().apply { add(to.index, removeAt(from.index)) }
    hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
}
```

- Call `performHapticFeedback()` inside `onMove` for reorder confirmation
- `HapticFeedbackType.SegmentFrequentTick` — tick on each position change (most common)
- `HapticFeedbackType.LongPress` — on drag start
- For drag start/commit haptics, apply to gesture modifier:
  ```kotlin
  Modifier.detectReorderAfterLongPress(state) {
      hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
  }
  ```
- No built-in drag-move haptics (continuous tick during drag) — must implement manually via custom gesture detector

---

## Animation & Snap Behavior

- **Dragging item**: Library applies `graphicsLayer` transform (translationX/Y) + `zIndex(1f)` automatically
- **Non-dragging items**: `animateItemModifier` (default: `Modifier.animateItem()`) smooths position changes
- **Drag cancelled**: `dragCancelledAnimation` parameter on `rememberReorderableLazyGridState` — default is a snap-back animation; can set to `NoDragCancelledAnimation()` to disable
- **Auto-scroll**: When dragged item enters scroll threshold zone, grid auto-scrolls; items move via `scrollMoveMode` (SWAP vs INSERT)
- **Settle**: On drag release, items animate to their final positions via Compose's built-in layout animation

---

## LazyVerticalGrid Gotchas

1. **Grid vs. list indexing**: `from.index` and `to.index` are linear indices in the grid's flat layout, NOT `(row, col)` pairs. For 4 columns, index 5 is row 1, col 1.
2. **Headers/footers**: If using section headers or footers, adjust indices in `onMove` — e.g., `to.index - 1` to account for a header.
3. **Column config**: Grid columns (`GridCells.Fixed(n)`, `GridCells.Adaptive(minWidth)`) are configured on `LazyVerticalGrid` itself, not in the reorderable state. The library reads layout info from `LazyGridState.layoutInfo`.
4. **`reorderable(state)` modifier**: Must be applied to `LazyVerticalGrid`'s modifier, not to individual items.
5. **`defaultDraggingModifier`**: In older examples (aclassen fork), you could pass `defaultDraggingModifier = Modifier` to `ReorderableItem` — in the main Calvin-LL library, dragging offset is applied automatically via `graphicsLayer`.
6. **Large items**: v2.4.1 fixed a bug where drag was lost when dragging large items.
7. **`onMove` timing**: v2.5.1 fixed a bug where `onMove` was called after `onDragStopped`. In current v3.1.0, `onMove` completes before drag ends.
8. **Horizontal grids**: `LazyHorizontalGrid` is supported but uses horizontal scroll direction for thresholds.

---

## Sources
- GitHub repo: https://github.com/Calvin-LL/Reorderable
- README: https://github.com/Calvin-LL/Reorderable/blob/main/README.md
- Source — `ReorderableLazyGrid.kt`: https://github.com/Calvin-LL/Reorderable/blob/main/reorderable/src/commonMain/kotlin/sh/calvin/reorderable/ReorderableLazyGrid.kt
- Source — `draggable.kt`: https://github.com/Calvin-LL/Reorderable/blob/main/reorderable/src/commonMain/kotlin/sh/calvin/reorderable/draggable.kt
- Releases: https://github.com/Calvin-LL/Reorderable/releases
- JetpackCompose.app catalog: https://www.jetpackcompose.app/compose-catalog/compose-reorderable
