package app.pjb.reactum.ui.preview

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.pjb.reactum.data.source.LocalLibrarySource
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Collapsed extreme of the sheet: the handle strip height (dp). */
internal const val HANDLE_STRIP_DP = 28f

/** Expanded extreme of the sheet: the preview panel height (dp). */
internal const val PREVIEW_PANEL_DP = 300f

/** Release velocity (dp/s) whose direction commits the snap, ignoring progress. */
private const val SNAP_FLING_DP_PER_SEC = 200f

/** Slow-release snap point: at or above this progress the sheet settles expanded. */
private const val SNAP_THRESHOLD = 0.5f

/**
 * The preview drawer surface. A single continuous [progress] (0 = collapsed handle strip,
 * 1 = expanded panel) drives the sheet height, so the panel follows the finger 1:1 during a
 * handle drag (no spring while dragging) and settles on release with a velocity-aware snap
 * to the nearest end (guide §3: MotionScheme.standard spatial spring, no overshoot). The
 * sheet keeps the previous surface relationship: it overlays the library grid, is anchored
 * above the navigation area, and the handle rides the sheet's moving top edge (rising as the
 * drawer opens). Committed state
 * changes from outside the drag (tap, back press, recreation) animate the progress.
 */
@Composable
fun PreviewSheet(
    source: LocalLibrarySource,
    tags: List<String>,
    gridColumns: Int,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val stripPx = with(density) { HANDLE_STRIP_DP.dp.toPx() }
    val panelPx = with(density) { PREVIEW_PANEL_DP.dp.toPx() }
    val rangePx = panelPx - stripPx
    val sheetSpring = MotionScheme.standard().defaultSpatialSpec<Float>()

    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableStateOf(if (expanded) 1f else 0f) }

    // Committed state flips (tap, back press, restore) animate the sheet to their extreme.
    LaunchedEffect(expanded) {
        if (!dragging) {
            progress.animateTo(if (expanded) 1f else 0f, sheetSpring)
        }
    }

    Box(
        modifier =
            modifier
                .height(
                    with(density) { (stripPx + rangePx * progress.value).toDp() },
                ).clip(RectangleShape),
    ) {
        // Collapsed at rest the sheet is the handle strip alone: the panel is not composed.
        if (progress.value > 0f) {
            PreviewPanel(
                source = source,
                tags = tags,
                gridColumns = gridColumns,
                modifier = Modifier.fillMaxSize(),
            )
        }
        HandleBar(
            onGrab = {
                dragging = true
                dragProgress = progress.value
            },
            onDrag = { deltaYPx ->
                dragProgress = (dragProgress - deltaYPx / rangePx).coerceIn(0f, 1f)
                scope.launch { progress.snapTo(dragProgress) }
            },
            onRelease = { velocityYPxPerSec ->
                dragging = false
                val target =
                    when {
                        abs(velocityYPxPerSec / density.density) > SNAP_FLING_DP_PER_SEC ->
                            if (velocityYPxPerSec < 0f) 1f else 0f
                        else -> if (dragProgress >= SNAP_THRESHOLD) 1f else 0f
                    }
                scope.launch { progress.animateTo(target, sheetSpring) }
                onExpandedChange(target > 0f)
            },
            onReleaseCancel = {
                dragging = false
                scope.launch { progress.animateTo(if (expanded) 1f else 0f, sheetSpring) }
            },
            onTapToggle = { onExpandedChange(!expanded) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
