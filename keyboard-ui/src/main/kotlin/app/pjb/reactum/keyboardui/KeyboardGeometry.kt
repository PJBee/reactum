package app.pjb.reactum.keyboardui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

// Derived keyboard-size geometry (2026-12-27 decision — replaces the fixed 152dp tile /
// 224dp surface of 6862bd5). Single source of truth for the IME strip and the app's
// preview drawer, which derive from the same functions so preview == IME.

/**
 * Tile aspect ratio: height = width / ASPECT. 1f = square tiles today (settled
 * 2026-12-27); a non-square future tile keeps the same derived-geometry formulas —
 * only this constant changes.
 */
const val KEYBOARD_TILE_ASPECT = 1f

/** Keyboard-size step bounds: 0 = Short (most tiles across) … 3 = Tall (fewest). */
const val KEYBOARD_HEIGHT_STEP_MIN = 0
const val KEYBOARD_HEIGHT_STEP_MAX = 3

/** Keyboard grid row bounds (TODO item 1): 1 = one row, 2 = two-row column-major grid. */
const val KEYBOARD_ROWS_MIN = 1
const val KEYBOARD_ROWS_MAX = 2

/** Default row count (one row, the settled 2026-12-26 layout). */
const val KEYBOARD_ROWS_DEFAULT = 1

/** Default keyboard-size step (2026-12-27 decision); the Settings slider defaults here. */
const val KEYBOARD_HEIGHT_STEP_DEFAULT = 2

/**
 * Horizontal gutter the strip formula subtracts before dividing: the panel column's
 * 8dp horizontal padding on each side (16dp total).
 */
private const val STRIP_GUTTER_DP = 16f

/** Inter-tile spacing of the HorizontalRow strip (Arrangement.spacedBy(4.dp)). */
private const val STRIP_GAP_DP = 4f

/** Tiles-visible base of n(s) = 5.4 − s (2026-12-27 decision). */
private const val STRIP_TILES_BASE = 5.4f

/** Vertical breathing room between the two grid rows (4dp, same token as the
 * inter-tile gap); zero when [KEYBOARD_ROWS_MAX] rows are not in play. */
private const val ROW_GAP_DP = 4f

/** Tap-target floor (guide §8): the 48dp minimum interactive size wins over the formula. */
const val KEYBOARD_TILE_MIN_DP = 48f

/**
 * Total-height cap: the keyboard may never exceed 45% of the CURRENT window height
 * (2026-12-27 clamp decision). Runtime-applied against [LocalConfiguration] window
 * height, so split-screen and rotation shrink the cap with the window.
 */
const val MAX_KEYBOARD_HEIGHT_FRACTION = 0.45f

/**
 * Column padding the content-height formula adds below the strip: 8dp top + 8dp
 * bottom ([KeyboardPanel]'s Column vertical padding).
 */
private const val STRIP_COLUMN_PADDING_DP = 16f

/**
 * Tiles visible across the screen width at step s, INCLUDING the peek of the next
 * tile: n(s) = 5.4 − s. The 5.4 base and the one-tile-per-step decrement are the
 * user's 2026-12-27 decision; n ≥ 2.4 (s ≤ 3) always shows ≥ 40% of the third
 * tile, never a sliver — the peek stays an affordance at every step.
 */
fun keyboardTilesAcross(step: Int): Float =
    STRIP_TILES_BASE - step.coerceIn(KEYBOARD_HEIGHT_STEP_MIN, KEYBOARD_HEIGHT_STEP_MAX)

/**
 * Cell side of the sticker-strip key-tap grid, derived from
 * the user's keyboard-size step and the screen width (2026-12-27 decision —
 * replaces the fixed 152dp tile / 224dp surface of commit 6862bd5):
 *
 *   tileW(s, screenW) = (screenW − 16dp gutter − 4dp × ⌈n(s) − 1⌉ gaps) / n(s)
 *
 * with n(s) = 5.4 − s tiles visible across (peek included) and the 16dp gutter =
 * the column's 8dp horizontal padding per side. Clamped to a 48dp floor (the
 * minimum tap target, guide §8) — the floor only fires on absurdly narrow windows.
 * Height is [KEYBOARD_TILE_ASPECT]-driven (square today), so width and height
 * scale together for any future non-square tile.
 */
fun keyboardTileSize(
    step: Int,
    screenWidthDp: Float,
): Dp = keyboardTileSizeDp(step, screenWidthDp).dp

/** Numeric form of [keyboardTileSize] (math unit tests and dp-agnostic callers). */
fun keyboardTileSizeDp(
    step: Int,
    screenWidthDp: Float,
): Float {
    val tiles = keyboardTilesAcross(step)
    // Gaps only count between WHOLE tiles: ⌈n − 1⌉ (the peeking tile's leading gap
    // is off-screen). Formula: (width − gutter − gaps) / tiles.
    val gaps = ceil(tiles - 1f).toInt()
    val raw = (screenWidthDp - STRIP_GUTTER_DP - STRIP_GAP_DP * gaps) / tiles
    return maxOf(raw, KEYBOARD_TILE_MIN_DP)
}

/**
 * Keyboard content height for step s on a screen [screenWidthDp] wide: the
 * strip row ([keyboardTileSize] / [KEYBOARD_TILE_ASPECT]) + the chips box
 * ([CHIPS_BOX_HEIGHT] = 56dp) + the column's vertical padding (16dp) = tileH + 72dp.
 */
fun keyboardContentHeight(
    step: Int,
    screenWidthDp: Float,
    rows: Int = KEYBOARD_ROWS_DEFAULT,
): Dp {
    val stripHeightDp = keyboardGridHeightDp(keyboardTileSizeDp(step, screenWidthDp), rows)
    return (stripHeightDp + CHIPS_BOX_HEIGHT.value + STRIP_COLUMN_PADDING_DP).dp
}

/**
 * Grid strip height for [rows] rows of [tileSizeDp] tiles: rows × tile height plus
 * one 4dp gap between rows (zero for a single row). The shared slot-height helper:
 * the panel's fixed-height slots, the height formulas and the tests all derive from
 * it, so a two-row slot can never drift from the content-height formula.
 */
fun keyboardGridHeightDp(
    tileSizeDp: Float,
    rows: Int,
): Float =
    tileSizeDp / KEYBOARD_TILE_ASPECT * rows.coerceIn(KEYBOARD_ROWS_MIN, KEYBOARD_ROWS_MAX) +
        ROW_GAP_DP * (rows.coerceIn(KEYBOARD_ROWS_MIN, KEYBOARD_ROWS_MAX) - 1)

/** dp form of [keyboardGridHeightDp] for panel slot modifiers. */
fun keyboardGridHeight(
    tileSize: Dp,
    rows: Int,
): Dp = keyboardGridHeightDp(tileSize.value, rows).dp

/**
 * Keyboard surface height clamped to [MAX_KEYBOARD_HEIGHT_FRACTION] of the CURRENT
 * window height (2026-12-27 clamp decision — window height is a runtime property,
 * so the cap is not baked into [keyboardContentHeight]; it never fires on emulator
 * portrait, e.g. 45% × 952dp ≈ 428dp > the tallest s=3 surface).
 */
fun keyboardSurfaceHeight(
    step: Int,
    screenWidthDp: Float,
    windowHeightDp: Float,
    rows: Int = KEYBOARD_ROWS_DEFAULT,
): Dp = minOf(keyboardContentHeight(step, screenWidthDp, rows).value, windowHeightDp * MAX_KEYBOARD_HEIGHT_FRACTION).dp

/**
 * Tile size for the IME panel, with the 45%-of-window cap folded into the TILE
 * (inverse of [keyboardContentHeight]: (cap − 72dp fixed chrome) / ASPECT) instead
 * of a Column height cap — a column cap clips the chips row when the derived
 * content exceeds it, this keeps every row rendered and the total height ≤ cap by
 * construction. The 48dp [KEYBOARD_TILE_MIN_DP] tap floor still wins over the cap.
 */
fun keyboardTileSizeCapped(
    step: Int,
    screenWidthDp: Float,
    windowHeightDp: Float,
    rows: Int = KEYBOARD_ROWS_DEFAULT,
): Dp {
    val boundedRows = rows.coerceIn(KEYBOARD_ROWS_MIN, KEYBOARD_ROWS_MAX)
    // Inverse of the height formula: the cap leaves room for the rows' tiles plus the
    // inter-row gap, so a two-row grid shrinks its tiles the same way one row does.
    val availableDp =
        windowHeightDp * MAX_KEYBOARD_HEIGHT_FRACTION -
            CHIPS_BOX_HEIGHT.value -
            STRIP_COLUMN_PADDING_DP -
            ROW_GAP_DP * (boundedRows - 1)
    val capTileDp = availableDp / (KEYBOARD_TILE_ASPECT * boundedRows)
    return maxOf(keyboardTileSizeDp(step, screenWidthDp), KEYBOARD_TILE_MIN_DP)
        .let {
            minOf(it, maxOf(capTileDp, KEYBOARD_TILE_MIN_DP))
        }.dp
}

/**
 * Column-major grid columns for [itemCount] sequence items (images then the Open
 * Reactum tile) at [rows] rows: columns of at most [rows] cells, filled top→bottom;
 * a partial final column is allowed (odd item count leaves the last column short,
 * which is exactly where the Open tile lands — bottom cell of the last column).
 */
fun keyboardColumnCount(
    itemCount: Int,
    rows: Int,
): Int = ceil(itemCount.toFloat() / rows.coerceIn(KEYBOARD_ROWS_MIN, KEYBOARD_ROWS_MAX)).toInt()

/**
 * Chips box height inside the bottom row: 4dp chip padding x2 + the 48dp FilterChip
 * (M3 chip container height) = 56dp — the row's tallest child (the 48dp IconButton
 * minimum target is shorter), so the action row / chips-only bar measures 56dp.
 */
internal val CHIPS_BOX_HEIGHT = 8.dp + 48.dp
