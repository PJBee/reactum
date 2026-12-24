package app.pjb.reactum.ui.preview

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.pjb.reactum.data.source.LocalLibrarySource
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Collapsed extreme of the sheet: the handle strip height (dp) — the tab's height ([HandleBar]
 *  composes the tab at exactly this size; 48dp per the 2:1 tab sizing, so the row contains
 *  the tab exactly and the stow math stays parametric). */
internal const val HANDLE_STRIP_DP = 48f

/** Expanded extreme of the sheet: the full drawer height — handle strip plus panel (dp). */
internal const val PREVIEW_PANEL_DP = 300f

/** Release velocity (dp/s) whose direction commits the snap, ignoring progress. */
private const val SNAP_FLING_DP_PER_SEC = 200f

/** Slow-release snap point: at or above this progress the sheet settles expanded. */
private const val SNAP_THRESHOLD = 0.5f

/**
 * The preview drawer surface. A single continuous [progress] (0 = collapsed handle strip,
 * 1 = expanded panel) drives the sheet height, so the panel follows the finger 1:1 during a
 * handle drag (no spring while dragging) and settles on release with a velocity-aware snap
 * to the nearest end (guide §3: MotionScheme.standard spatial spring at 70% stiffness, no overshoot). The
 * sheet overlays the library grid and anchors FLUSH at the bottom of the host's content area
 * — zero clearance: the collapsed handle's ground contact touches the navigation-area
 * boundary (the host's Scaffold pads content above the system nav bar). The handle sits at
 * the drawer's top edge (rising as the drawer opens), with the preview panel below it.
 * Committed state changes from
 * outside the drag (tap, back press, recreation) animate the progress. [onDraggingChange]
 * reports the drag state so the host can gate its outside-tap dismiss layer on the drawer
 * being open or mid-drag.
 *
 * The drawer stows as ONE welded unit: [HandleStrip, PreviewPanel] compose at fixed sizes and
 * translate together by a single offset driven by [progress] — the handle stays attached to the
 * panel's top edge (strip bottom == panel top) at every progress, moving 1:1 with it. The sheet
 * box keeps its full height and clips at its bottom edge, so the panel slides out below that
 * edge instead of collapsing section by section; the strip stays fully visible in every state.
 * Grid and chips keep their shapes and positions; only the unit's position changes.
 */
@Composable
fun PreviewSheet(
    source: LocalLibrarySource,
    tags: List<String>,
    gridColumns: Int,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val stripPx = with(density) { HANDLE_STRIP_DP.dp.toPx() }
    val panelPx = with(density) { PREVIEW_PANEL_DP.dp.toPx() }
    val rangePx = panelPx - stripPx
    // 70% of MotionScheme.standard() stiffness (700f, damping 0.9f): ~30% slower tap/snap, no overshoot.
    val sheetSpring = spring<Float>(stiffness = 490f, dampingRatio = 0.9f)

    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    val dragging = remember { mutableStateOf(false) }
    val dragProgress = remember { mutableStateOf(if (expanded) 1f else 0f) }

    // Committed state flips (tap, back press, restore) animate the sheet to their extreme.
    LaunchedEffect(expanded) {
        if (!dragging.value) {
            progress.animateTo(if (expanded) 1f else 0f, sheetSpring)
        }
    }
    // Drag-state reporting for the host's dismiss layer (gate: open or mid-drag).
    LaunchedEffect(dragging.value) { onDraggingChange(dragging.value) }

    Box(
        modifier =
            modifier
                .height(with(density) { (stripPx + rangePx).toDp() })
                .clip(RectangleShape),
    ) {
        // The drawer is ONE rigid unit — [HandleStrip, PreviewPanel] at fixed sizes, stacked
        // and translated together by a single offset — so the handle stays welded to the
        // panel's top edge at EVERY progress: strip bottom == panel top, and both move by
        // identical deltas (the offset is the only motion). The offset slides the unit down
        // as the drawer collapses; the sheet box (fixed at full height, clipped at its
        // bottom edge) clips the panel out below. No animated container height, no overflow:
        // the unit never re-lays-out and the strip is never covered by the panel.
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .offset(y = with(density) { (rangePx * (1f - progress.value)).toDp() }),
        ) {
            HandleStrip(
                progress = progress,
                rangePx = rangePx,
                density = density,
                sheetSpring = sheetSpring,
                expanded = expanded,
                onExpandedChange = onExpandedChange,
                dragging = dragging,
                dragProgress = dragProgress,
            )
            // Fixed-height panel: requiredHeight keeps the interior layout identical at every
            // progress (no weighted re-flow of grid vs chips mid-animation), so the unit
            // translates and the panel slides out below the sheet's bottom edge instead of
            // collapsing section by section. Collapsed at rest the unit is the handle strip
            // alone: the panel is not composed.
            if (progress.value > 0f) {
                PreviewPanel(
                    source = source,
                    tags = tags,
                    gridColumns = gridColumns,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .requiredHeight(with(density) { rangePx.toDp() }),
                )
            }
        }
        PreviewTopHairline(progress = progress, rangePx = rangePx, stripPx = stripPx)
    }
}

/**
 * The extended preview top border: a full-width 1dp onSurfaceVariant line — the same outline
 * the tab is drawn with — welded to the panel's top edge (unit top + strip height) so it rises
 * with the drawer and reads as one continuous line the tab sits on. CONSTANT ALPHA: the color
 * is fixed and never animated; only y moves, so the line's opacity never changes with progress.
 * Stowed (progress 0) the line sits a half-stroke below the sheet's bottom edge (== screen
 * bottom) — fully outside the sheet's clip, hence off-screen, not faded; opening carries it up
 * whole (full stroke visible the moment it clears the edge) to flush at the panel top. Composed
 * AFTER the drawer unit so the panel never covers it once on-screen.
 */
@Composable
private fun PreviewTopHairline(
    progress: Animatable<Float, AnimationVector1D>,
    rangePx: Float,
    stripPx: Float,
) {
    // Border color read in composable context (the draw lambda is not composable).
    val borderColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 1f.dp.toPx()
        // Sheet-local y of the panel top edge + half a stroke: stroke TOP edge welded to the
        // panel top, so expanded the line sits flush inside the panel's first row and stowed
        // it is wholly past the sheet's clip edge.
        val y = rangePx * (1f - progress.value) + stripPx + stroke / 2f
        drawLine(
            color = borderColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
        )
    }
}

/**
 * The drawer's fixed top row: the CENTERED SOFT TAB from [HandleBar] (96×40dp, inside the
 * 48dp touch floor), horizontally centered (no band surface). Bottom-center alignment welds
 * the tab's baseline to the row bottom == panel top at every progress. The extended preview
 * top border lives in the sheet (drawn over the unit, welded to the panel top edge) so it is
 * never covered by the panel; the tab's baseline rides that same continuous line. The row
 * height feeds the sheet's travel math parametrically (range = panel − strip, sheet height =
 * strip + range), so the math tracks any strip height. Drag/snap wiring is the sheet's:
 * [dragging]/[dragProgress] are shared state the sheet's snap animation reads.
 */
@Composable
private fun HandleStrip(
    progress: Animatable<Float, AnimationVector1D>,
    rangePx: Float,
    density: Density,
    sheetSpring: FiniteAnimationSpec<Float>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    dragging: MutableState<Boolean>,
    dragProgress: MutableState<Float>,
) {
    val scope = rememberCoroutineScope()
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(HANDLE_STRIP_DP.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        HandleBar(
            progress = progress.value,
            onGrab = {
                dragging.value = true
                dragProgress.value = progress.value
            },
            onDrag = { deltaYPx ->
                dragProgress.value = (dragProgress.value - deltaYPx / rangePx).coerceIn(0f, 1f)
                scope.launch { progress.snapTo(dragProgress.value) }
            },
            onRelease = { velocityYPxPerSec ->
                dragging.value = false
                val target =
                    when {
                        abs(velocityYPxPerSec / density.density) > SNAP_FLING_DP_PER_SEC ->
                            if (velocityYPxPerSec < 0f) 1f else 0f
                        else -> if (dragProgress.value >= SNAP_THRESHOLD) 1f else 0f
                    }
                scope.launch { progress.animateTo(target, sheetSpring) }
                onExpandedChange(target > 0f)
            },
            onReleaseCancel = {
                dragging.value = false
                scope.launch { progress.animateTo(if (expanded) 1f else 0f, sheetSpring) }
            },
            onTapToggle = { onExpandedChange(!expanded) },
        )
    }
}
