package app.pjb.reactum.ui.preview

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.pjb.reactum.data.source.LocalLibrarySource
import app.pjb.reactum.keyboardui.KEYBOARD_HEIGHT_STEP_DEFAULT
import app.pjb.reactum.keyboardui.KEYBOARD_ROWS_DEFAULT
import app.pjb.reactum.keyboardui.keyboardSurfaceHeight
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Collapsed extreme of the sheet: the handle strip height (dp) — the tab's height ([HandleBar]
 *  composes the tab at exactly this size; 48dp per the 2:1 tab sizing, so the row contains
 *  the tab exactly and the stow math stays parametric). */
internal const val HANDLE_STRIP_DP = 48f

/**
 * Expanded extreme of the sheet: the full drawer height — handle strip plus panel (dp).
 * The panel area is the REAL IME surface height ([keyboardSurfaceHeight] at the user's
 * keyboard-size step and current window — the same derived geometry the IME panel uses),
 * not an arbitrary number: the preview must be the height of the actual keyboard at the
 * user's step. Derived, never hardcoded; PreviewPanelTest's IME-height-equivalence test
 * pins the two surfaces together.
 */
internal fun previewPanelDp(
    keyboardHeightStep: Int,
    screenWidthDp: Float,
    screenHeightDp: Float,
    rows: Int = KEYBOARD_ROWS_DEFAULT,
): Float =
    HANDLE_STRIP_DP +
        keyboardSurfaceHeight(keyboardHeightStep, screenWidthDp, screenHeightDp, rows).value

/**
 * The sheet's two working pixel lengths at [keyboardHeightStep]: the collapsed handle
 * strip and the open range (panel height − strip) the drag/snap animates over. Window
 * size comes from [LocalConfiguration] — the same runtime source PreviewSheet reads.
 * Pure derivation from [keyboardHeightStep]: when the step changes while the drawer is
 * OPEN (e.g. the Settings keyboard-size slider), the open range — and with it the sheet's
 * height and the panel area — recomputes live, no collapse/recreate needed.
 */
@Composable
private fun sheetRangePx(
    keyboardHeightStep: Int,
    rows: Int = KEYBOARD_ROWS_DEFAULT,
): Pair<Float, Float> {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val stripPx = with(density) { HANDLE_STRIP_DP.dp.toPx() }
    val panelPx =
        with(density) {
            previewPanelDp(
                keyboardHeightStep,
                configuration.screenWidthDp.toFloat(),
                configuration.screenHeightDp.toFloat(),
                rows,
            ).dp.toPx()
        }
    return stripPx to (panelPx - stripPx)
}

/** Release velocity (dp/s) whose direction commits the snap, ignoring progress. */
private const val SNAP_FLING_DP_PER_SEC = 200f

/**
 * Animates the sheet's open-range pixel length toward [targetRangePx] (owner 2027-01-01:
 * keyboard-size slider steps AND the rows toggle spring instead of popping — the slider
 * never animated before). MotionScheme spatial spring; reduced motion snaps via the
 * platform duration scale (same convention as ItemMotion). The FIRST target seeds with a
 * snap so entering the screen with restored settings doesn't animate from the default.
 */
@Composable
private fun animatedRangePx(targetRangePx: Float): Float {
    val rangePxAnim = remember { Animatable(targetRangePx) }
    var seeded by remember { mutableStateOf(false) }
    val rangeMotionSpec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(targetRangePx) {
        if (!seeded) {
            rangePxAnim.snapTo(targetRangePx)
            seeded = true
        } else {
            rangePxAnim.animateTo(targetRangePx, rangeMotionSpec)
        }
    }
    return rangePxAnim.value
}

/**
 * Invisible dismiss layer for the preview drawer: a tap anywhere outside the sheet
 * collapses it through the committed path (no scrim — the host content stays visible).
 * Gated on the drawer being open or mid-drag so the host content stays fully tappable
 * when collapsed. Shared by every host (Library, Settings) so both keep one dismiss
 * contract.
 */
@Composable
fun PreviewDismissLayer(
    active: Boolean,
    onDismiss: () -> Unit,
) {
    if (!active) return
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .semantics { testTag = "preview-dismiss-layer" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onDismiss() },
    )
}

/** Slow-release snap point: at or above this progress the sheet settles expanded. */
private const val SNAP_THRESHOLD = 0.5f

/** Single continuous handle line stroke width (dp): drawn DIRECTLY on one open path (no
 *  clip-to-fill outline trick — the line is not the tab's outline), onSurfaceVariant,
 *  constant alpha; 1dp matches the handle's visual line weight. */
private const val LINE_STROKE_DP = 1f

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
 * outside the drag (tap, back press, recreation) animate the progress.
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
    // Keyboard-size step 0..3 (2026-12-27 decision): the sheet's expanded height derives
    // from the SAME geometry function the IME uses, at the user's step — preview == IME.
    keyboardHeightStep: Int = KEYBOARD_HEIGHT_STEP_DEFAULT,
    /** Grid row count 1..2 (TODO item 1); drives the same derived height as the IME. */
    rows: Int = KEYBOARD_ROWS_DEFAULT,
    darkTheme: Boolean? = null,
    wallpaperColors: Boolean = false,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val (stripPx, targetRangePx) = sheetRangePx(keyboardHeightStep, rows)
    val rangePx = animatedRangePx(targetRangePx)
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
                    keyboardHeightStep = keyboardHeightStep,
                    rows = rows,
                    darkTheme = darkTheme,
                    wallpaperColors = wallpaperColors,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .requiredHeight(with(density) { rangePx.toDp() }),
                )
            }
        }
        PreviewTopLine(progress = progress, rangePx = rangePx, stripPx = stripPx)
    }
}

/**
 * The drawer's single continuous handle line: ONE open [Path] stroked [LINE_STROKE_DP] in
 * onSurfaceVariant — a horizontal run from the left screen edge, curving UP over the tab
 * silhouette ([HandleBar]'s tab contour: left foot arc → side → top corner → top edge → top
 * corner → side → right foot arc), then a horizontal run to the right screen edge. NO line
 * along the tab's bottom: the baseline chord inside the footprint is fill-only (never stroked)
 * and there is no separate straight segment crossing the feet — the runs meet the contour
 * exactly at the foot-arc tangents, so the stroke reads as one continuous line. CONSTANT ALPHA: the
 * color is fixed and never animated; only y moves, so the line's opacity never changes with
 * progress. Welded to the panel top (unit top + strip height): the tab's contour is
 * translated so its baseline (the foot-arc feet, where the arcs are tangent to the
 * horizontal) lands exactly on the panel top, and the horizontal runs share that same y
 * when expanded — the foot arcs depart horizontally, so run and arc are tangent-continuous
 * at both feet and the stroke reads as one line (no tick, no step). A constant full-stroke
 * offset instead would leave a 1-stroke vertical tick at each foot and a visible step
 * where the arc curves away, so the offset is a stow lift only: [stroke] · (1 − progress),
 * full when stowed, zero when expanded, shrinking with the panel top as it rises. Stowed
 * (progress 0) the horizontal runs lie wholly past the sheet's bottom edge (== screen
 * bottom) — fully outside the sheet's clip, antialias included, hence off-screen, not
 * faded, while the tab's curved outline portion stays on-screen with the tab. The runs
 * meet the contour at the foot-arc tangents (never along the baseline foot segment, which
 * is fill-only). Composed AFTER the drawer unit so the panel never covers it once on-screen.
 */
@Composable
private fun PreviewTopLine(
    progress: Animatable<Float, AnimationVector1D>,
    rangePx: Float,
    stripPx: Float,
) {
    // Line color read in composable context (the draw lambda is not composable).
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = LINE_STROKE_DP.dp.toPx()
        // Panel top edge in sheet-local coords. Stow lift: hairline centre sits
        // stroke · (1 − progress) below panelTop — a FULL stroke when stowed, so the
        // horizontal runs (stroke spans y ± stroke/2, i.e. panelTop + stroke/2 ..
        // panelTop + 1.5·stroke at progress 0) lie wholly past the clip edge (== panelTop
        // when stowed) with zero stroke pixels on-screen, antialias included; and ZERO when
        // expanded, so the runs share the foot-arc tangent y (panelTop) and join the arcs
        // tangent-continuously at both feet. The foot connect ticks below have exactly
        // this length, vanishing at the expanded extreme.
        val panelTop = rangePx * (1f - progress.value) + stripPx
        val y = panelTop + stroke * (1f - progress.value)
        // Tab centred horizontally (the strip's BottomCenter alignment puts it at the sheet
        // centre): the contour's left edge sits here.
        val tabLeft = (size.width - TAB_WIDTH_DP.dp.toPx()) / 2f
        // Foot-arc tangent x (dp from the tab's left edge): where the curve lifts off the
        // baseline — SIDE_X_DP minus the foot radius; the runs meet the contour here, never
        // along the baseline foot segment (fill-only).
        val footDx = (SIDE_X_DP - FOOT_ARC_R_DP).dp.toPx()
        val footL = tabLeft + footDx
        val footR = tabLeft + TAB_WIDTH_DP.dp.toPx() - footDx
        // Tab baseline rides the panel top: translate the contour so its baseline (local
        // y = TAB_HEIGHT_DP) lands on panelTop — the arc tangents sit on that edge.
        val tabTop = panelTop - TAB_HEIGHT_DP.dp.toPx()
        // ONE open subpath: left run → connect tick up to the left arc tangent (length =
        // stow lift, zero when expanded) → contour (arc → side → top → side → arc) →
        // connect tick down to the right arc tangent → right run. Single stroke, same
        // y and same footDx formula mirrored for both feet — no cap gaps or T-junctions.
        val path =
            Path().apply {
                moveTo(0f, y)
                lineTo(footL, y)
                lineTo(footL, panelTop)
                tabPathOn(scale = density, left = tabLeft, top = tabTop, includeFootBaseline = false)
                lineTo(footR, y)
                lineTo(size.width, y)
            }
        drawPath(path = path, color = lineColor, style = Stroke(width = stroke))
    }
}

/**
 * The drawer's fixed top row: the CENTERED SOFT TAB from [HandleBar] (108×40dp, inside the
 * 48dp touch floor), horizontally centered (no band surface). Bottom-center alignment welds
 * the tab's baseline to the row bottom == panel top at every progress. The single continuous
 * handle line lives in the sheet (drawn over the unit, welded to the panel top edge, curving
 * up over the tab) so it is never covered by the panel; the tab's baseline rides that same
 * line. The row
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
