package app.pjb.reactum.keyboardui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ChipShapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Resting (unselected) chip corner radius — the Expressive 12dp (CornerMedium) token.
 * Single source shared by [ExpressiveChipShapes] and [ExpressiveTagChip]'s morph target
 * (motion pass 2026-12-30).
 */
public val ExpressiveChipRestCornerRadius: Dp = 12.dp

/**
 * Pressed chip corner radius — the Expressive 8dp (CornerSmall) token. Single source
 * shared by [ExpressiveChipShapes.pressedShape] and [ExpressiveTagChip]'s morph: pressed
 * is a target of the SAME animated radius as rest/selected (chip-morph fix 2027-01-01),
 * so press/release morph continuously instead of snapping.
 */
public val ExpressiveChipPressedCornerRadius: Dp = 8.dp

/**
 * M3 Expressive selection shape morph for every tag chip (user decision 2026-12-27,
 * option b; m3.material.io chips spec): the Expressive update raised the chip corner
 * from the 8dp baseline to 12dp (= CornerMedium) and made the selected state fully
 * rounded (CornerFull = CircleShape — a pill at chip height), while the pressed state
 * returns to 8dp (= CornerSmall). Mirrors material3 1.5.0's default chip shapes
 * (`Shapes.defaultChipShapes` <- ChipsTokens) expressed as explicit shape tokens so
 * the treatment is visible at the call site. Shared by the keyboard panel chips, the
 * library filter chips, and the image editor chips.
 */
val ExpressiveChipShapes =
    ChipShapes(
        // Resting container: Expressive corner radius (baseline 8dp -> 12dp, m3.material.io).
        shape = RoundedCornerShape(ExpressiveChipRestCornerRadius),
        // Selected: fully rounded pill (CornerFull token).
        selectedShape = CircleShape,
        // Pressed: back to the small corner (CornerSmall token).
        pressedShape = RoundedCornerShape(ExpressiveChipPressedCornerRadius),
    )
