package app.pjb.reactum.keyboardui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ChipShapes
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * M3 Expressive tag chip (motion pass 2026-12-30; morph fix 2027-01-01): the material3
 * 1.5.0 chips DO carry a built-in selection shape animation — `Chip` resolves the
 * pressed > selected > rest shape slots and morphs between corner-based slot shapes on
 * `MotionScheme.fastSpatial` (`ChipKt.shapeByInteraction` -> internal `AnimatedShapeState`;
 * verified against the resolved 1.5.0 artifact). The choppiness the owner reported came
 * from this wrapper fighting that mechanism: a static 8dp `pressedShape` (snap on press,
 * snap-back on release) plus a separate rest/selected radius animating against the
 * library's own animator (select ran 8dp -> 12dp -> pill in two steps). This wrapper now
 * coordinates one animated radius across all three states on the same tokens:
 *
 * - Shape: ONE [Animatable] corner radius spans rest [ExpressiveChipRestCornerRadius]
 *   (12dp), pressed [ExpressiveChipPressedCornerRadius] (8dp) and the selected fully-
 *   rounded pill (measured chip height / 2 — the CircleShape equivalent at chip height),
 *   so press, release, select and deselect are each a single continuous morph on
 *   `fastSpatialSpec`. The morphing shape is deliberately not a `CornerBasedShape`, so
 *   the library's internal animator stays out and this `Animatable` is the sole animator
 *   ([ChipMorphShape]); the same shape fills all three `ChipShapes` slots, making the
 *   chip state-agnostic.
 * - Colors: container/label/leading-icon/border animate on `fastEffectsSpec` (color =
 *   effects spec, never overshoots). Targets reproduce the variant C emphasis exactly
 *   (planning/color-contrast-spec.md §4.4/§4.5/§4.10): selected = solid `primary`/
 *   `onPrimary`; unselected = the 1.5.0 flat-chip defaults (transparent container,
 *   `onSurfaceVariant` label, `primary` icon — all verified against the resolved
 *   FilterChipTokens) with the border overridden to `outline`.
 *
 * Selection logic stays immediate — only the visuals morph. Reduced motion snaps
 * automatically: animation-core applies the platform duration scale inside `animateTo`
 * (verified against animation-core 1.13.1), so no explicit guard is needed here.
 *
 * Disabled chips (read-mode editor tags) render the component defaults un-animated —
 * identical to the pre-wrapper call sites.
 */
@Composable
public fun ExpressiveTagChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    if (!enabled) {
        DisabledTagChip(selected, onClick, label, modifier, leadingIcon, interactionSource)
        return
    }
    val heightPx = remember { mutableIntStateOf(0) }
    // Pressed feeds the SAME morph radius as rest/selected — collected from the caller's
    // source when provided, else an internally remembered one handed to the chip.
    val effectiveInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by effectiveInteractionSource.collectIsPressedAsState()
    val shape = chipMorphShape(selected, pressed, heightPx)
    val colors = chipMorphColors(selected)
    // Border width stays at the unselected default in both states — the selected default
    // border is faint/transparent, so a width difference is invisible.
    val unselectedBorder =
        FilterChipDefaults.filterChipBorder(enabled = true, selected = false, borderColor = colorScheme.outline)
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.onSizeChanged { heightPx.intValue = it.height },
        enabled = true,
        label = label,
        leadingIcon = leadingIcon,
        shapes =
            ChipShapes(
                // One morphing shape in every slot: the library picks pressed > selected >
                // rest, and all branches resolve to the same animated radius.
                shape = shape,
                selectedShape = shape,
                pressedShape = shape,
            ),
        // The animated colors go into BOTH the unselected and selected slots so the chip
        // is state-agnostic — the morph itself carries the transition. The unselected
        // leading-icon param keeps the component default (`primary`), which equals the
        // unselected animation target, so the icon morphs seamlessly across states.
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = colors.container,
                labelColor = colors.label,
                selectedContainerColor = colors.container,
                selectedLabelColor = colors.label,
                selectedLeadingIconColor = colors.icon,
            ),
        border = BorderStroke(unselectedBorder.width, colors.border),
        interactionSource = effectiveInteractionSource,
    )
}

/** Resting chip render for read-mode (disabled) editor tags: the exact expression the
 * pre-wrapper call sites used — component defaults, no morph. */
@Composable
private fun DisabledTagChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier,
    leadingIcon: @Composable (() -> Unit)?,
    interactionSource: MutableInteractionSource?,
) {
    val colorScheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = false,
        label = label,
        leadingIcon = leadingIcon,
        shapes = ExpressiveChipShapes,
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = false,
                selected = selected,
                borderColor = colorScheme.outline,
            ),
        colors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = colorScheme.primary,
                selectedLabelColor = colorScheme.onPrimary,
                selectedLeadingIconColor = colorScheme.onPrimary,
            ),
        interactionSource = interactionSource,
    )
}

/** Shape morph: ONE animated corner radius across the three Expressive chip states —
 * rest [ExpressiveChipRestCornerRadius], pressed [ExpressiveChipPressedCornerRadius],
 * selected pill (measured height / 2). Pressed is a target of the same radius, so every
 * transition is a single continuous morph — no snap, no two-step 8dp -> 12dp -> pill.
 * The first measurement snaps so an initially-selected chip doesn't morph square -> pill
 * on screen load (a load artifact, not a state change). */
@Composable
private fun chipMorphShape(
    selected: Boolean,
    pressed: Boolean,
    heightPx: IntState,
): Shape {
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val restRadiusPx = remember(density) { with(density) { ExpressiveChipRestCornerRadius.toPx() } }
    val pressedRadiusPx = remember(density) { with(density) { ExpressiveChipPressedCornerRadius.toPx() } }
    val radius = remember(restRadiusPx) { Animatable(restRadiusPx) }
    var measured by remember { mutableStateOf(false) }
    LaunchedEffect(selected, pressed, heightPx.intValue) {
        val height = heightPx.intValue
        if (height == 0) return@LaunchedEffect
        val target = chipMorphTargetRadiusPx(pressed, selected, height, restRadiusPx, pressedRadiusPx)
        if (!measured) {
            radius.snapTo(target)
            measured = true
        } else {
            radius.animateTo(target, motionScheme.fastSpatialSpec())
        }
    }
    return remember(radius) { ChipMorphShape(radius.asState()) }
}

/** The morph target radius in px for a chip state: pressed wins in every state (M3
 * Expressive: pressing returns the chip to the small corner), then selected (pill =
 * measured height / 2 — the CircleShape equivalent at chip height), else rest.
 * Pure function — the morph's deterministic core (unit-tested). */
internal fun chipMorphTargetRadiusPx(
    pressed: Boolean,
    selected: Boolean,
    heightPx: Int,
    restRadiusPx: Float,
    pressedRadiusPx: Float,
): Float =
    when {
        pressed -> pressedRadiusPx
        selected -> heightPx / 2f
        else -> restRadiusPx
    }

/** Chip shape driven by the morph's single animated radius. Deliberately NOT a
 * `CornerBasedShape`: material3 1.5.0's chip morphs corner-based slot shapes with its own
 * internal animator (`ChipKt.shapeByInteraction` -> internal `AnimatedShapeState` on
 * `fastSpatial`; verified against the resolved 1.5.0 artifact), which would chase this
 * radius as a second animator. As a plain [Shape] the library renders it as-is and the
 * [Animatable] above is the sole animator — one spring, one target, continuous morphs. */
private class ChipMorphShape(
    private val radiusPx: State<Float>,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(density) {
            RoundedCornerShape(radiusPx.value.toDp()).createOutline(size, layoutDirection, density)
        }
}

/** The four animated morph colors (effects spec — no overshoot). */
@Composable
private fun chipMorphColors(selected: Boolean): ChipMorphColors {
    val colorScheme = MaterialTheme.colorScheme
    val motionScheme = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else Color.Transparent,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "chipContainer",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "chipLabel",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.primary,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "chipIcon",
    )
    // Border: unselected = `outline` (§4.10); selected = the 1.5.0 default selected
    // border. BorderStroke exposes no color accessor; chip borders are solid, so read
    // the SolidColor value (Transparent fallback keeps the morph sane if the default
    // ever changes shape).
    val selectedBorder = FilterChipDefaults.filterChipBorder(enabled = true, selected = true)
    val selectedBorderColor = (selectedBorder.brush as? SolidColor)?.value ?: Color.Transparent
    val borderColor by animateColorAsState(
        targetValue = if (selected) selectedBorderColor else colorScheme.outline,
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "chipBorder",
    )
    return ChipMorphColors(
        container = containerColor,
        label = labelColor,
        icon = iconColor,
        border = borderColor,
    )
}

private data class ChipMorphColors(
    val container: Color,
    val label: Color,
    val icon: Color,
    val border: Color,
)
