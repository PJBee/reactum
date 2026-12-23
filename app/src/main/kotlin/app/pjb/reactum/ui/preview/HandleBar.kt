package app.pjb.reactum.ui.preview

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import app.pjb.reactum.R

/** Pill displacement clamp while dragging (dp). */
private const val PILL_FOLLOW_DP = 12f

/**
 * Persistent preview handle: M3 sheet pill (32x4dp, onSurfaceVariant). The strip is the
 * drawer's grab handle: a vertical drag reports raw finger deltas and the release velocity
 * so the host sheet can drive its progress 1:1 with the finger; tap toggles as fallback
 * (guide §8: 48dp hit target on the 28dp strip). The pill follows the finger while dragging
 * and springs back on release — MotionScheme.standard, no overshoot (guide §3). Host sits
 * above the navigation bar area.
 */
@Composable
@Suppress("LongMethod") // Drag handle: gesture adapter wiring + pill surface in one node
fun HandleBar(
    onGrab: () -> Unit,
    onDrag: (deltaYPx: Float) -> Unit,
    onRelease: (velocityYPxPerSec: Float) -> Unit,
    onReleaseCancel: () -> Unit,
    onTapToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val handleLabel = stringResource(R.string.preview_keyboard)
    // Gesture callbacks change identity every recomposition; the gesture modifier must not go stale.
    val currentOnGrab by rememberUpdatedState(onGrab)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnReleaseCancel by rememberUpdatedState(onReleaseCancel)
    val currentOnTapToggle by rememberUpdatedState(onTapToggle)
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
                    .previewHandleDrag(
                        onGrab = {
                            dragging = true
                            dragOffset = 0f
                            currentOnGrab()
                        },
                        onDrag = { deltaYPx ->
                            currentOnDrag(deltaYPx)
                            dragOffset =
                                (dragOffset + deltaYPx / density.density)
                                    .coerceIn(-PILL_FOLLOW_DP, PILL_FOLLOW_DP)
                        },
                        onRelease = { velocityYPxPerSec ->
                            dragging = false
                            dragOffset = 0f
                            currentOnRelease(velocityYPxPerSec)
                        },
                        onReleaseCancel = {
                            dragging = false
                            dragOffset = 0f
                            currentOnReleaseCancel()
                        },
                    ).clickable { currentOnTapToggle() }
                    .semantics {
                        testTag = "handle-bar-expand"
                        contentDescription = handleLabel
                    },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .offset(y = pillOffset.dp)
                        .size(32.dp, 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
    }
}

/**
 * Vertical-drag gesture adapter for the handle strip: reports raw finger deltas and the
 * release velocity (EMA of per-event velocity, ignoring single-event spikes) so the host
 * sheet drives its progress 1:1 with the finger.
 */
private fun Modifier.previewHandleDrag(
    onGrab: () -> Unit,
    onDrag: (deltaYPx: Float) -> Unit,
    onRelease: (velocityYPxPerSec: Float) -> Unit,
    onReleaseCancel: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        var lastNanos = 0L
        var velocityYPxPerSec = 0f
        detectVerticalDragGestures(
            onDragStart = {
                lastNanos = 0L
                velocityYPxPerSec = 0f
                onGrab()
            },
            onDragEnd = { onRelease(velocityYPxPerSec) },
            onDragCancel = { onReleaseCancel() },
            onVerticalDrag = { _, dragAmountPx ->
                val now = System.nanoTime()
                val dtSec = (now - lastNanos) / 1_000_000_000f
                lastNanos = now
                if (dtSec > 0f) {
                    velocityYPxPerSec = 0.5f * velocityYPxPerSec + 0.5f * (dragAmountPx / dtSec)
                }
                onDrag(dragAmountPx)
            },
        )
    }
