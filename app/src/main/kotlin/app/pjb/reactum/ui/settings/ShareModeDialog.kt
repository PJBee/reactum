package app.pjb.reactum.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.pjb.reactum.R
import app.pjb.reactum.data.prefs.ShareInMode
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp as lerpColor

/**
 * Import-mode selection dialog: tapping the "Import from other apps" row morphs it
 * into this container showing BOTH modes as selectable rows (title + description +
 * radio indication); select-to-apply-and-close, back/outside tap dismisses.
 *
 * Hand-rolled rect morph (the Compose `Modifier.morph` API does NOT exist in the
 * resolved stack — verified against compose-bom 2026.12.00 jars): the surface rect
 * (position + size, layout-driven so on-screen bounds track the animation) is
 * interpolated between [anchorBounds] (the row card's on-screen rect) and the
 * surface's own settled rect, measured on first layout. Corner radius interpolates
 * card → dialog, surface color surfaceBright (row card) → surfaceContainerHigh
 * (variant C §4.2), and the dialog content crossfades in
 * from the morph midpoint (the slab carries the row card's identity early). Local
 * standard() motion (§3): damped spatial spec — no overshoot — for the rect, the
 * effects spec for the independently-fading backdrop scrim. The overlay stays
 * composed through the exit morph (parent drops it via [onExitComplete]).
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Compose surface: one cohesive morphing dialog by design
internal fun ShareModeDialog(
    open: Boolean,
    anchorBounds: Rect,
    selectedMode: ShareInMode,
    onSelect: (ShareInMode) -> Unit,
    onDismiss: () -> Unit,
    onExitComplete: () -> Unit,
) {
    BackHandler(enabled = open, onBack = onDismiss)
    MaterialTheme(motionScheme = MotionScheme.standard()) {
        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        // 0 = collapsed onto the row card, 1 = settled dialog rect.
        val morph = remember { Animatable(0f) }
        // Settled (centered, width-capped slab) rect of the surface, measured on
        // first layout; the morph interpolates anchorBounds → this.
        var targetBounds by remember { mutableStateOf<Rect?>(null) }
        // True once the morph rect branch has been laid out at least once. The
        // surface stays invisible until then: targetBounds is measured from the
        // pre-measurement frame (a dialog-size slab), and opening alpha on
        // targetBounds alone would flash that slab for the frame before the rect
        // branch repositions to the card rect. The rect branch's own
        // onGloballyPositioned flips this, so the first visible frame is the
        // morph at t=0 (card rect), never the pre-measurement slab.
        var morphReady by remember { mutableStateOf(false) }
        // Centered-slab cap: wrap content capped at 560dp, but on narrower screens
        // (phones) leave M3's 24dp screen margins so the morph target is a centered
        // slab instead of a full-bleed sheet.
        val slabMaxWidth = minOf(560.dp, (LocalConfiguration.current.screenWidthDp - 48).dp)
        LaunchedEffect(open, anchorBounds, targetBounds) {
            when {
                !open -> {
                    morph.animateTo(0f, spatialSpec)
                    onExitComplete()
                }
                targetBounds != null -> morph.animateTo(1f, spatialSpec)
            }
        }
        // Backdrop scrim fades independently of the rect morph (M3 scrim @ 32%).
        val scrimAlpha by animateFloatAsState(
            targetValue = if (open) 1f else 0f,
            animationSpec = effectsSpec,
            label = "shareDialogScrim",
        )
        val density = LocalDensity.current
        val t = morph.value
        val card = anchorBounds
        val target = targetBounds
        val shapeSize = target?.let { Size(it.width, it.height) } ?: Size.Zero
        val cardRadiusPx =
            MaterialTheme.shapes.medium.topStart
                .toPx(shapeSize, density)
        val dialogRadiusPx =
            MaterialTheme.shapes.extraLarge.topStart
                .toPx(shapeSize, density)
        val morphShape = RoundedCornerShape(CornerSize(lerp(cardRadiusPx, dialogRadiusPx, t)))
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f * scrimAlpha),
                    ).clickable(onClick = onDismiss),
            )
            Surface(
                modifier =
                    Modifier
                        .then(
                            if (target != null && !card.isEmpty) {
                                val rect = lerp(card, target, t)
                                Modifier
                                    .align(Alignment.TopStart)
                                    .offset {
                                        IntOffset(rect.left.roundToInt(), rect.top.roundToInt())
                                    }.size(
                                        width = with(density) { rect.width.toDp() },
                                        height = with(density) { rect.height.toDp() },
                                    ).clip(morphShape)
                            } else {
                                // Pre-measurement frame: natural centered layout
                                // (width-capped slab so the settled morph target is
                                // a centered slab, never full-bleed), invisible.
                                Modifier.align(Alignment.Center).widthIn(max = slabMaxWidth)
                            },
                        ).onGloballyPositioned {
                            if (targetBounds == null) {
                                // Pre-measurement frame: capture the settled target rect.
                                targetBounds = it.boundsInRoot()
                            } else if (!morphReady) {
                                // Morph rect branch laid out (target measured, card non-empty):
                                // reveal the surface now that it sits at the morph rect.
                                morphReady = true
                            }
                        }.graphicsLayer {
                            // Invisible until the morph rect branch has been laid out, so the
                            // first visible frame is the morph at t=0 (card rect), never the
                            // pre-measurement dialog-size slab (see [morphReady]).
                            alpha = if (morphReady) 1f else 0f
                        }.semantics {
                            testTag = "share-dialog"
                            dialog()
                        },
                color =
                    lerpColor(
                        // Variant C §4.2: morph starts at surfaceBright — equal to the row
                        // card it grows from, so the first frame is invisible — and settles
                        // at surfaceContainerHigh (both ends changed together).
                        MaterialTheme.colorScheme.surfaceBright,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        t,
                    ),
                shape = morphShape,
            ) {
                // Content crossfade: hidden while the slab still reads as the row
                // card, fades in from the morph midpoint (and back out on dismiss).
                // Fixed at the settled size so text never re-wraps mid-morph; the
                // surface clips it to the animated silhouette.
                Box(
                    Modifier
                        .then(
                            if (target != null) {
                                Modifier.size(
                                    width = with(density) { target.width.toDp() },
                                    height = with(density) { target.height.toDp() },
                                )
                            } else {
                                Modifier
                            },
                        ).graphicsLayer { alpha = (t * 2f - 1f).coerceIn(0f, 1f) },
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.share_title),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        ShareInMode.entries.forEach { mode ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .semantics(mergeDescendants = true) {
                                            testTag = "share-${mode.name.lowercase()}"
                                            role = Role.RadioButton
                                        }.clickable { onSelect(mode) },
                            ) {
                                RadioButton(selected = selectedMode == mode, onClick = null)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(mode.labelRes()),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = stringResource(mode.descriptionRes()),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Label of a share mode; [SettingsScreen] reads it for the row's trailing indicator. */
internal fun ShareInMode.labelRes(): Int =
    when (this) {
        ShareInMode.QUICK -> R.string.share_quick
        ShareInMode.REVIEW -> R.string.share_review
    }

private fun ShareInMode.descriptionRes(): Int =
    when (this) {
        ShareInMode.QUICK -> R.string.share_quick_supporting
        ShareInMode.REVIEW -> R.string.share_review_supporting
    }
