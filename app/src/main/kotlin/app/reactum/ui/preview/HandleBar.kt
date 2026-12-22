package app.reactum.ui.preview

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R
import kotlin.math.abs

/** Pill displacement clamp while dragging (dp). */
private const val PILL_FOLLOW_DP = 12f

/** Vertical drag distance that commits an expand/collapse (dp). */
private const val DRAG_COMMIT_DP = 24f

/** Visual variants of the preview handle; the user picks after comparing screenshots. */
enum class HandleVariant {
    /** A: pure M3 sheet pill, no label. */
    Pill,

    /** B: pill + "Preview keyboard" label beside it. */
    PillWithLabel,
}

/**
 * Persistent preview handle: M3 sheet pill (32x4dp, onSurfaceVariant). Drag up expands the
 * preview panel, drag down collapses, tap toggles as fallback (guide §8: 48dp hit target on
 * the 28dp strip). The pill follows the finger while dragging and snaps back with a damped
 * spring — MotionScheme.standard, no overshoot (guide §3). Host sits above the navigation
 * bar area.
 */
@Composable
@Suppress("LongMethod") // Drag handle: gesture detection + two visual variants in one surface
fun HandleBar(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    variant: HandleVariant = HandleVariant.Pill,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val commitPx = with(density) { DRAG_COMMIT_DP.dp.toPx() }
    val handleLabel = stringResource(R.string.preview_keyboard)
    // Damped spatial spring for the snap-back (standard scheme: no expressive overshoot).
    val snapSpec = MotionScheme.standard().defaultSpatialSpec<Float>()
    // Pill displacement in dp: follows the finger while dragging, springs back on release.
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val pillOffset =
        animateFloatAsState(
            targetValue = dragOffset,
            animationSpec = if (dragging) spring() else snapSpec,
            label = "pill-offset",
        ).value
    Box(modifier = modifier.semantics { testTag = "handle-bar" }) {
        // Outer node carries "handle-bar"; the interactive node carries "handle-bar-expand".
        // (A clickable node merges descendant semantics — tags must live on distinct nodes.)
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Guide §8: 48dp hit target on the 28dp visual strip.
                    .minimumInteractiveComponentSize()
                    .height(28.dp)
                    .pointerInput(expanded) {
                        var totalDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragging = true
                                totalDrag = 0f
                            },
                            onDragEnd = {
                                dragging = false
                                if (abs(totalDrag) >= commitPx) {
                                    when {
                                        totalDrag < 0f && !expanded -> onExpandedChange(true)
                                        totalDrag > 0f && expanded -> onExpandedChange(false)
                                    }
                                }
                                dragOffset = 0f
                            },
                            onDragCancel = {
                                dragging = false
                                dragOffset = 0f
                            },
                            onVerticalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                dragOffset =
                                    (dragOffset + dragAmount / density.density)
                                        .coerceIn(-PILL_FOLLOW_DP, PILL_FOLLOW_DP)
                            },
                        )
                    }.clickable { onExpandedChange(!expanded) }
                    .semantics {
                        testTag = "handle-bar-expand"
                        contentDescription = handleLabel
                    },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.offset(y = pillOffset.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp, 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant),
                )
                if (variant == HandleVariant.PillWithLabel) {
                    Text(
                        text = stringResource(R.string.preview_keyboard),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
