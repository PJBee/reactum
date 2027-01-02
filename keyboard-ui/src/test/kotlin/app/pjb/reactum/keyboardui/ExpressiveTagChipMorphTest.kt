package app.pjb.reactum.keyboardui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Deterministic checks for the tag-chip morph target radius (chip-morph fix 2027-01-01):
 * pressed wins in every state, selected morphs to the pill (measured height / 2), else
 * rest — one continuous radius across all three Expressive states. */
class ExpressiveTagChipMorphTest {
    @Test
    fun restingChipHoldsRestRadius() {
        assertEquals(
            REST_RADIUS_PX,
            chipMorphTargetRadiusPx(
                pressed = false,
                selected = false,
                heightPx = CHIP_HEIGHT_PX,
                restRadiusPx = REST_RADIUS_PX,
                pressedRadiusPx = PRESSED_RADIUS_PX,
            ),
            0f,
        )
    }

    @Test
    fun pressedChipReturnsToSmallCorner() {
        assertEquals(
            PRESSED_RADIUS_PX,
            chipMorphTargetRadiusPx(
                pressed = true,
                selected = false,
                heightPx = CHIP_HEIGHT_PX,
                restRadiusPx = REST_RADIUS_PX,
                pressedRadiusPx = PRESSED_RADIUS_PX,
            ),
            0f,
        )
    }

    @Test
    fun pressedSelectedChipAlsoReturnsToSmallCorner() {
        // M3 Expressive: pressing a selected chip morphs to the small corner too; the
        // release morph then runs pressed -> pill in ONE step (no 8dp -> 12dp -> pill).
        assertEquals(
            PRESSED_RADIUS_PX,
            chipMorphTargetRadiusPx(
                pressed = true,
                selected = true,
                heightPx = CHIP_HEIGHT_PX,
                restRadiusPx = REST_RADIUS_PX,
                pressedRadiusPx = PRESSED_RADIUS_PX,
            ),
            0f,
        )
    }

    @Test
    fun selectedChipMorphsToPillAtHalfMeasuredHeight() {
        assertEquals(
            CHIP_HEIGHT_PX / 2f,
            chipMorphTargetRadiusPx(
                pressed = false,
                selected = true,
                heightPx = CHIP_HEIGHT_PX,
                restRadiusPx = REST_RADIUS_PX,
                pressedRadiusPx = PRESSED_RADIUS_PX,
            ),
            0f,
        )
    }

    private companion object {
        // Stand-in px values: the function is unit-agnostic; the chip feeds it density-
        // converted token radii and its measured height.
        const val REST_RADIUS_PX = 12f
        const val PRESSED_RADIUS_PX = 8f
        const val CHIP_HEIGHT_PX = 64
    }
}
