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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * Default width of the dynamic gradient edge fades on the keyboard's horizontally scrolling
 * rows — the chip viewport AND the image strip (library parity: LibraryTagChipRow's
 * TAG_FADE_WIDTH_DP, :app). Narrower than the library's 48dp because the keyboard viewports
 * are bounded by the 48dp action buttons (chips) / the panel gutter (strip) instead of a
 * dedicated seat: 24dp (half a button) fades the content without veiling more of the row
 * than needed.
 */
private const val ROW_FADE_WIDTH_DP = 24

/**
 * Platform reduced-motion signal: `animator_duration_scale == 0` means animations are
 * disabled (Android accessibility), so the fades snap instead of animating.
 */
private const val ANIMATOR_DURATION_SCALE_KEY = "animator_duration_scale"

/**
 * Dynamic horizontal edge fades (guide §5 "Row edge fade") — the ONE shared, symmetric,
 * state-driven helper for every horizontally scrolling row: the keyboard chip viewport and
 * image strip (default width) and the library filter bar's pencil-seat edge (48dp, :app).
 *
 * Behavior: each edge shows its fade only while content hides in that direction — leading
 * fade on [canScrollBackward], trailing on [canScrollForward]; neither when the content fits;
 * both in the middle. Alphas animate with the theme's effects spec (no overshoot; snapped
 * under platform reduced motion) so a fade never pops in abruptly when scrolling starts
 * (owner report 2026-12-30, TODO items 6/7). Overlaid, never resizing the row — callers
 * bound heights with `height(IntrinsicSize.Min)` where siblings need it.
 *
 * RTL: the boxes align Start/End (mirroring) AND the gradient colors follow the resolved
 * layout direction — `Brush.horizontalGradient` lists colors in absolute left-to-right order
 * and does not itself mirror.
 *
 * The two scrollable row kinds expose their scrollability differently (ScrollState vs
 * LazyListState), so the caller reads the flags (still inside composition → snapshot-
 * observed). A fade box is composed only while its edge flag is set and animates its alpha
 * in from 0 — see [EdgeFadeBox] for why it must not stay composed. [startTestTag] /
 * [endTestTag] expose the fade nodes to instrumented tests while their flag is set.
 */
@Composable
fun BoxScope.HorizontalScrollEdgeFades(
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    fadeWidth: Dp = ROW_FADE_WIDTH_DP.dp,
    startTestTag: String? = null,
    endTestTag: String? = null,
) {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Absolute left-to-right color order: the leading-edge fade is opaque at the leading
    // edge (left in LTR, right in RTL) and fades toward center; the trailing edge mirrors.
    val startBrush =
        Brush.horizontalGradient(
            if (rtl) listOf(Color.Transparent, surface) else listOf(surface, Color.Transparent),
        )
    val endBrush =
        Brush.horizontalGradient(
            if (rtl) listOf(surface, Color.Transparent) else listOf(Color.Transparent, surface),
        )
    val fadeSpec = rememberFadeAnimationSpec()
    if (canScrollBackward) {
        EdgeFadeBox(Alignment.CenterStart, startBrush, fadeWidth, fadeSpec, startTestTag)
    }
    if (canScrollForward) {
        EdgeFadeBox(Alignment.CenterEnd, endBrush, fadeWidth, fadeSpec, endTestTag)
    }
}

/**
 * One edge fade overlay: composed only while its edge flag is set, alpha animated in from
 * 0 so the fade never pops in abruptly when scrolling starts (owner report 2026-12-30).
 * The conditional composition is load-bearing, not just state hygiene: a `fillMaxHeight`
 * box composed inside a wrap-content parent (the image strip's capped Box) would take the
 * parent's max height and STRETCH the row (measured: panel grew from its derived height
 * to the 320dp grid cap — the drift guard `renderedSurfaceHeightMatchesKeyboardHeightConstant`
 * catches it). Removal is instant; the entrance carries the smoothness.
 */
@Composable
private fun BoxScope.EdgeFadeBox(
    alignment: Alignment,
    brush: Brush,
    fadeWidth: Dp,
    fadeSpec: AnimationSpec<Float>,
    edgeTestTag: String?,
) {
    // Entrance flag flips after first frame → animateFloatAsState runs 0→1 instead of
    // starting at the target (which would pop in).
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = fadeSpec,
        label = "edge-fade",
    )
    Box(
        modifier =
            Modifier
                .align(alignment)
                .fillMaxHeight()
                .width(fadeWidth)
                .alpha(alpha)
                .background(brush)
                .then(edgeTestTag?.let { Modifier.semantics { testTag = it } } ?: Modifier),
    )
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
