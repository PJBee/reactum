package app.pjb.reactum.keyboard

import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_DEFAULT
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_MAX
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_MIN
import app.pjb.reactum.keyboardui.KEYBOARD_ROWS_DEFAULT
import app.pjb.reactum.keyboardui.KEYBOARD_TILE_ASPECT
import app.pjb.reactum.keyboardui.KEYBOARD_TILE_MIN_DP
import app.pjb.reactum.keyboardui.MAX_KEYBOARD_HEIGHT_FRACTION
import app.pjb.reactum.keyboardui.OPEN_TILE_GAP_MAX_DP
import app.pjb.reactum.keyboardui.OPEN_TILE_GAP_MIN_DP
import app.pjb.reactum.keyboardui.OPEN_TILE_LABEL_FONT_MAX_SP
import app.pjb.reactum.keyboardui.OPEN_TILE_LABEL_FONT_MIN_SP
import app.pjb.reactum.keyboardui.keyboardColumnCount
import app.pjb.reactum.keyboardui.keyboardContentHeight
import app.pjb.reactum.keyboardui.keyboardGridHeightDp
import app.pjb.reactum.keyboardui.keyboardSurfaceHeight
import app.pjb.reactum.keyboardui.keyboardTileSizeCapped
import app.pjb.reactum.keyboardui.keyboardTileSizeDp
import app.pjb.reactum.keyboardui.keyboardTilesAcross
import app.pjb.reactum.keyboardui.openTileGapDp
import app.pjb.reactum.keyboardui.openTileLabelFontSizeSp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Math unit test for the derived keyboard-size geometry (2026-12-27 decision): the
 * n(s) = 5.4 − s tiles-across curve, the tile-width formula
 * (screenW − 16 gutter − 4·⌈n−1⌉ gaps)/n, content height tileW/ASPECT + 72dp, and
 * both clamps (48dp tap floor; 45%-of-window cap). Pure JVM — no device.
 */
class KeyboardGeometryTest {
    /** n(s): 5.4 at s=0 shrinking by 1/step to 2.4 at s=3 — the ≥40% peek invariant. */
    @Test
    fun tilesAcrossFollowsFivePointFourCurve() {
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            assertEquals(5.4f - s.toFloat(), keyboardTilesAcross(s), 1e-4f)
        }
        // Peek rationale: n ≥ 2.4 always shows ≥ 40% of the third tile, never a sliver.
        assertTrue(keyboardTilesAcross(KEYBOARD_HEIGHT_STEP_MAX) >= 2.4f)
        // Out-of-range steps coerce into the bounds (provider is an untrusted seam).
        assertEquals(keyboardTilesAcross(KEYBOARD_HEIGHT_STEP_MAX), keyboardTilesAcross(99))
        assertEquals(keyboardTilesAcross(KEYBOARD_HEIGHT_STEP_MIN), keyboardTilesAcross(-1))
    }

    /** tileW(s, screenW) on typical widths — hand-computed from the formula. */
    @Test
    fun tileSizeMatchesFormulaOnTypicalWidths() {
        // Phone portrait, 411dp (emulator-5554 class): n=3.4 at s=2 → 3 whole gaps.
        // (411 − 16 − 4·3)/3.4 = 383/3.4 ≈ 112.65dp — no clamp fires.
        assertEquals((411f - 16f - 12f) / 3.4f, keyboardTileSizeDp(2, 411f), 1e-3f)
        // 360dp width at s=0: n=5.4 → 5 gaps: (360 − 16 − 20)/5.4 = 324/5.4 = 60dp.
        assertEquals(60f, keyboardTileSizeDp(0, 360f), 1e-3f)
        // 360dp at s=3: n=2.4 → 2 gaps: (360 − 16 − 8)/2.4 = 336/2.4 = 140dp.
        assertEquals(140f, keyboardTileSizeDp(3, 360f), 1e-3f)
        // Monotonic: taller step → strictly larger tile at the same width.
        for (screenW in listOf(320f, 411f, 600f, 900f)) {
            for (s in KEYBOARD_HEIGHT_STEP_MIN until KEYBOARD_HEIGHT_STEP_MAX) {
                assertTrue(
                    "step $s not taller than ${s + 1} at $screenW dp",
                    keyboardTileSizeDp(s + 1, screenW) > keyboardTileSizeDp(s, screenW),
                )
            }
        }
    }

    /** The 48dp tap floor fires on absurdly narrow windows — never on phones. */
    @Test
    fun tileFloorFiresOnTinyWindows() {
        // 200dp window at s=3: raw = (200 − 24)/2.4 ≈ 73dp — floor must NOT fire.
        assertEquals((200f - 24f) / 2.4f, keyboardTileSizeDp(3, 200f), 1e-3f)
        // 120dp window at s=0: raw = (120 − 36)/5.4 ≈ 15.6dp — floor wins.
        assertEquals(KEYBOARD_TILE_MIN_DP, keyboardTileSizeDp(0, 120f), 1e-4f)
    }

    /** Content height = tileW / ASPECT + 56dp chips + 16dp padding = tileW + 72dp. */
    @Test
    fun contentHeightIsTilePlusSeventyTwo() {
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            for (screenW in listOf(320f, 411f, 840f)) {
                assertEquals(
                    keyboardTileSizeDp(s, screenW) / KEYBOARD_TILE_ASPECT + 72f,
                    keyboardContentHeight(s, screenW).value,
                    1e-3f,
                )
            }
        }
    }

    /**
     * The 45% cap fires only on short windows (split-screen/landscape/rotation) — it
     * never fires on emulator portrait (45% × ~900dp ≈ 405dp > the tallest s=3 surface
     * ≈ 212dp) and never fires at the default step on phones.
     */
    @Test
    fun surfaceHeightCapFiresOnShortWindowsOnly() {
        // Emulator portrait, 411×952dp: cap 428.4dp — every step uncapped.
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            assertEquals(
                "cap fired at step $s on portrait",
                keyboardContentHeight(s, 411f).value,
                keyboardSurfaceHeight(s, 411f, 952f).value,
                1e-4f,
            )
        }
        // Short 411×400dp window (split-screen): cap 180dp < the s=3 surface (≈233dp).
        assertEquals(
            400f * MAX_KEYBOARD_HEIGHT_FRACTION,
            keyboardSurfaceHeight(3, 411f, 400f).value,
            1e-4f,
        )
        // …but the shortest surface (s=0, ≈141dp) still sits below the cap.
        assertEquals(
            keyboardContentHeight(0, 411f).value,
            keyboardSurfaceHeight(0, 411f, 400f).value,
            1e-4f,
        )
    }

    /** Default step is the middle-tall stop (settled 2026-12-27), inside the bounds. */
    @Test
    fun defaultStepInsideBounds() {
        assertTrue(KEYBOARD_HEIGHT_STEP_DEFAULT in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX)
        assertEquals(2, KEYBOARD_HEIGHT_STEP_DEFAULT)
    }

    /**
     * Rows drift guard (TODO item 1): rows=1 — the explicit and default row counts —
     * keeps the settled one-row formulas bit-for-bit (golden values above unchanged).
     */
    @Test
    fun oneRowFormulasUnchanged() {
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            for (screenW in listOf(320f, 411f, 840f)) {
                assertEquals(
                    keyboardContentHeight(s, screenW).value,
                    keyboardContentHeight(s, screenW, 1).value,
                    0f,
                )
                assertEquals(
                    keyboardContentHeight(s, screenW).value,
                    keyboardContentHeight(s, screenW, KEYBOARD_ROWS_DEFAULT).value,
                    0f,
                )
            }
        }
    }

    /** Two rows: same tile size, height grows by exactly one tile height + 4dp gap. */
    @Test
    fun twoRowHeightGrowsByTilePlusGap() {
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            val screenW = 411f
            val tile = keyboardTileSizeDp(s, screenW)
            assertEquals(
                tile / KEYBOARD_TILE_ASPECT * 2f + 4f + 72f,
                keyboardContentHeight(s, screenW, 2).value,
                1e-3f,
            )
            // The cap does not fire on a tall window: tile size is rows-independent.
            assertEquals(
                tile,
                keyboardTileSizeCapped(s, screenW, 4000f, 2).value,
                1e-3f,
            )
            assertEquals(
                tile / KEYBOARD_TILE_ASPECT * 2f + 4f,
                keyboardGridHeightDp(tile, 2),
                1e-3f,
            )
        }
    }

    /** The 45% cap inverse: two-row cap shrinks tiles so the surface lands on the cap. */
    @Test
    fun twoRowCapShrinksTilesToCap() {
        val windowH = 300f
        val capped = keyboardTileSizeCapped(2, 411f, windowH, 2)
        assertEquals(
            windowH * MAX_KEYBOARD_HEIGHT_FRACTION,
            keyboardSurfaceHeight(2, 411f, windowH, 2).value,
            1e-3f,
        )
        assertTrue("cap should shrink tiles at 300dp window", capped.value < keyboardTileSizeDp(2, 411f))
        assertTrue("cap must respect the 48dp tap floor", capped.value >= KEYBOARD_TILE_MIN_DP)
    }

    /** Column-major columns: ceil(sequence / rows); sequence = images + Open tile. */
    @Test
    fun columnCountFollowsColumnMajorChunking() {
        // Sequence = images + Open tile: 4+1=5 → 3 columns (Open alone, new column).
        assertEquals(3, keyboardColumnCount(5, 2))
        // 3+1=4 → 2 columns (Open bottom cell of the last column).
        assertEquals(2, keyboardColumnCount(4, 2))
        // 2+1=3 → 2 columns (Open alone at the top of a new column).
        assertEquals(2, keyboardColumnCount(3, 2))
        // One row degenerates: one column per sequence item.
        assertEquals(5, keyboardColumnCount(5, 1))
    }

    /**
     * Open Reactum tile content sizing (TODO item 4, fix 2027-01-02): the label starts
     * at the labelSmall 11sp floor on a Short tile and scales up to the 16sp cap on a
     * Tall tile (411dp phone: 69.4dp → 161.25dp); the mark/label gap bounds 2..4dp.
     * Neither helper may drop below its pre-fix fixed values.
     */
    @Test
    fun openTileContentScalesBetweenShortAndTall() {
        val screenW = 411f
        val shortTile = keyboardTileSizeDp(KEYBOARD_HEIGHT_STEP_MIN, screenW)
        val tallTile = keyboardTileSizeDp(KEYBOARD_HEIGHT_STEP_MAX, screenW)
        // Short: 10% of 69.4dp = 6.9sp → 11sp floor (the pre-fix fixed label size).
        assertEquals(OPEN_TILE_LABEL_FONT_MIN_SP, openTileLabelFontSizeSp(shortTile), 1e-4f)
        // Tall: 10% of 161.25dp = 16.1sp → 16sp cap.
        assertEquals(OPEN_TILE_LABEL_FONT_MAX_SP, openTileLabelFontSizeSp(tallTile), 1e-4f)
        // Monotonic non-decreasing across steps; strictly larger at Tall than Short.
        var previous = 0f
        for (s in KEYBOARD_HEIGHT_STEP_MIN..KEYBOARD_HEIGHT_STEP_MAX) {
            val font = openTileLabelFontSizeSp(keyboardTileSizeDp(s, screenW))
            assertTrue("label font shrank from step ${s - 1} to $s", font >= previous)
            previous = font
        }
        assertTrue(
            "Tall label must outgrow the Short label",
            openTileLabelFontSizeSp(tallTile) > openTileLabelFontSizeSp(shortTile),
        )
        // Gap: 2dp floor at Short (1.7dp raw), 4dp cap at Tall (4.0dp raw).
        assertEquals(OPEN_TILE_GAP_MIN_DP, openTileGapDp(shortTile), 1e-4f)
        assertTrue(openTileGapDp(tallTile) in OPEN_TILE_GAP_MIN_DP..OPEN_TILE_GAP_MAX_DP)
        assertTrue(openTileGapDp(tallTile) > openTileGapDp(shortTile))
        // Clamps hold at absurd tile sizes too (48dp floor tile / huge tablet tile).
        assertEquals(OPEN_TILE_LABEL_FONT_MIN_SP, openTileLabelFontSizeSp(KEYBOARD_TILE_MIN_DP), 1e-4f)
        assertEquals(OPEN_TILE_LABEL_FONT_MAX_SP, openTileLabelFontSizeSp(600f), 1e-4f)
        assertEquals(OPEN_TILE_GAP_MIN_DP, openTileGapDp(KEYBOARD_TILE_MIN_DP), 1e-4f)
        assertEquals(OPEN_TILE_GAP_MAX_DP, openTileGapDp(600f), 1e-4f)
    }
}
