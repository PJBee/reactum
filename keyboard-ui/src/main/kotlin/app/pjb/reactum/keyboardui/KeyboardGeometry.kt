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

// Open Reactum tile content sizing (TODO item 4, 2027-01-02): the mark and label used
// to stay at a fixed 24dp Icon + 11sp label, which read as a tiny stamp inside a Tall
// tile (~161dp). Sizing is a pure function of the derived tile side, so the preview and
// the IME (both consuming the same tile size) render identical content at every
// Short..Tall step and row count.

/**
 * Fraction of the tile's inner width the flower mark may fill. The mark renders as a
 * square sized to min(this × inner width, the height left above the label): ~46% of
 * the tile at Short on a 411dp phone (the two-line label takes the bottom) and ~56-59%
 * at Medium..Tall.
 */
const val OPEN_TILE_MARK_WIDTH_FRACTION = 0.62f

/**
 * Label font-size fraction of the tile side: 10% of the tile → 11sp floor at Short
 * (the previous fixed size, also [OPEN_TILE_LABEL_FONT_MIN_SP]) up to a 16sp cap at
 * Tall (~161dp tile on a 411dp phone). Keeps the label legible at Short and lets it
 * grow with the tile instead of staying 11sp in a large square.
 */
private const val OPEN_TILE_LABEL_FONT_FRACTION = 0.10f
const val OPEN_TILE_LABEL_FONT_MIN_SP = 11f
const val OPEN_TILE_LABEL_FONT_MAX_SP = 16f

/**
 * Label line height as a ratio of its font size: labelSmall's built-in 16/11 ≈ 1.45
 * reads too airy once the label scales up, and the two-line Short block needs to stay
 * compact enough to leave the mark room. 1.25 is the tight-but-readable single-line ratio.
 */
const val OPEN_TILE_LABEL_LINE_HEIGHT_RATIO = 1.25f

/**
 * Tile-inner padding around the mark + label column (4dp on all sides): keeps the mark
 * inside the small-shape clip at every size without crowding the Short tile's two-line
 * label against the edge.
 */
val OPEN_TILE_CONTENT_PADDING: Dp = 4.dp

/**
 * Gap between mark and label: 2.5% of the tile side, 2dp floor … 4dp cap — 2dp at
 * Short (previously the fixed value), 4dp at Tall.
 */
private const val OPEN_TILE_GAP_FRACTION = 0.025f
const val OPEN_TILE_GAP_MIN_DP = 2f
const val OPEN_TILE_GAP_MAX_DP = 4f

/** Open Reactum label font size (sp) for a tile of [tileSizeDp]; clamped to 11..16sp. */
fun openTileLabelFontSizeSp(tileSizeDp: Float): Float =
    (tileSizeDp * OPEN_TILE_LABEL_FONT_FRACTION).coerceIn(
        OPEN_TILE_LABEL_FONT_MIN_SP,
        OPEN_TILE_LABEL_FONT_MAX_SP,
    )

/** Gap (dp) between the Open Reactum mark and label for a tile of [tileSizeDp]; clamped to 2..4dp. */
fun openTileGapDp(tileSizeDp: Float): Float =
    (tileSizeDp * OPEN_TILE_GAP_FRACTION).coerceIn(
        OPEN_TILE_GAP_MIN_DP,
        OPEN_TILE_GAP_MAX_DP,
    )
