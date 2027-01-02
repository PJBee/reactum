package app.pjb.reactum.keyboardui

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Default width of the soft trailing edge fade on the keyboard's horizontally scrolling
 * rows — the chip viewport AND the image strip. The library filter bar no longer fades
 * (it sits under the Haze glass chrome since 2027-01-02), so the keyboard is the only
 * consumer. The keyboard viewports are bounded by the 48dp action buttons (chips) / the
 * panel gutter (strip), so 24dp fades the content without veiling more of the row than
 * needed.
 */
private const val ROW_FADE_WIDTH_DP = 24

/**
 * Alpha cap for the end fade. A full-opacity `surfaceContainer` gradient over row content
 * read as a white bar (owner report 2026-12-31: the old symmetric leading fade washed the
 * clipped selected chip / strip photos white at scroll end); 0.65 read too subtle on
 * device (owner 2026-12-31), so the cap is 0.8: still a soft edge vignette — trailing
 * content stays readable — with enough presence to signal the hidden edge.
 */
private const val MAX_FADE_ALPHA = 0.8f

/**
 * Platform reduced-motion signal: `animator_duration_scale == 0` means animations are
 * disabled (Android accessibility), so the fades snap instead of animating.
 */
private const val ANIMATOR_DURATION_SCALE_KEY = "animator_duration_scale"

/**
 * Soft trailing edge fade (guide §5 "Row edge fade") — the ONE shared helper for every
 * horizontally scrolling row: the keyboard chip viewport and image strip (default width)
 * and the library filter bar's pencil-seat edge (40dp, :app).
 *
 * A fade is an affordance for content AHEAD, so only the end edge fades: it shows while
 * [canScrollForward] hides content and is absent when the row fits or the scroll reaches
 * the end. The leading edge gets no wash — clipped/peeking content already signals the
 * hidden side, and the old symmetric leading fade popped in as a white bar at scroll end
 * (owner report 2026-12-31).
 *
 * The overlay stays composed and its alpha animates between 0 and [MAX_FADE_ALPHA] on the
 * theme's effects spec (no overshoot; snapped under platform reduced motion) so the fade
 * eases in AND out — no pop on appear or disappear. Height comes from an outer
 * `matchParentSize` container (excluded from the parent's measurement) with the fade box
 * filling it: a `fillMaxHeight` box composed directly inside a wrap-content parent (the
 * image strip's capped Box) would take the parent's max height and STRETCH the row
 * (measured: panel grew from its derived height to the 320dp grid cap — the drift guard
 * `renderedSurfaceHeightMatchesKeyboardHeightConstant` catches it).
 *
 * RTL: the container aligns End (mirrors to the left edge) AND the gradient colors follow
 * the resolved layout direction — `Brush.horizontalGradient` lists colors in absolute
 * left-to-right order and does not itself mirror.
 *
 * The two scrollable row kinds expose their scrollability differently (ScrollState vs
 * LazyListState), so the caller reads the flag (still inside composition → snapshot-
 * observed). [endTestTag] exposes the fade node to instrumented tests while
 * [canScrollForward] is set.
 */
@Composable
fun BoxScope.HorizontalScrollEdgeFades(
    canScrollForward: Boolean,
    fadeWidth: Dp = ROW_FADE_WIDTH_DP.dp,
    endTestTag: String? = null,
) {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Absolute left-to-right color order: opaque at the trailing edge (right in LTR, left
    // in RTL), fading toward center.
    val endBrush =
        Brush.horizontalGradient(
            if (rtl) listOf(surface, Color.Transparent) else listOf(Color.Transparent, surface),
        )
    val alpha by animateFloatAsState(
        targetValue = if (canScrollForward) MAX_FADE_ALPHA else 0f,
        animationSpec = rememberFadeAnimationSpec(),
        label = "edge-fade",
    )
    // matchParentSize is a BoxScope member (Modifier extension) in this Compose version —
    // no import; the container fills the parent Box's size without affecting its measurement.
    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .width(fadeWidth)
                    .alpha(alpha)
                    .background(endBrush)
                    .then(
                        if (canScrollForward && endTestTag != null) {
                            Modifier.semantics { testTag = endTestTag }
                        } else {
                            Modifier
                        },
                    ),
        )
    }
}

/** Effects-spec fade animation (guide §3: color/opacity, no overshoot); snaps when the
 * platform reduced-motion signal disables animations. */
@Composable
private fun rememberFadeAnimationSpec(): AnimationSpec<Float> {
    val context = LocalContext.current
    val reducedMotion =
        remember(context) {
            Settings.Global.getFloat(context.contentResolver, ANIMATOR_DURATION_SCALE_KEY, 1f) == 0f
        }
    return if (reducedMotion) {
        snap()
    } else {
        MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    }
}
