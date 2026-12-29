package app.pjb.reactum.ui.library

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.pjb.reactum.keyboardui.R

/** Hero footprint: large enough to read as a brand mark above the headline, small enough
 * to never crowd the (single-line) empty-library copy. 96dp = 2x the 48dp touch-target
 * floor, matching the visual weight of a section icon in the other empty states. */
private const val HERO_SIZE_DP = 96

/** Hero tint alpha over `primary`: owner 2026-12-29 called the `primaryContainer` tint
 * "too subtle" (~1.2:1 on the default red canvas). 0.65 blends to a dusty terracotta
 * (~3.5:1 light) — visible but softer than full primary. Size stays 96dp until the owner
 * judges; revisit alpha (0.75) only if the screen evidence says 0.65 is still too subtle. */
private const val HERO_TINT_ALPHA = 0.65f

/**
 * The empty-state hero: the app's monochrome six-petal flower mark
 * (`keyboard-ui` `ic_reactum_flower` — the same source of truth as the IME open-app icon,
 * guide §8) rendered at 96dp and tinted `primary` at [HERO_TINT_ALPHA], so one brand mark
 * serves both surfaces: the alpha keeps it semantic/dynamic-palette friendly while reading
 * clearly on light and dark canvases (owner 2026-12-29: `primaryContainer` was too subtle).
 * The mark's built-in 18-degree lean is kept as-is (owner decision 2026-12-29: no redraw,
 * no rotation). History: the MaterialShapes 8-petal `Flower` was rejected (fixed petal
 * count, unrotatable phase), then a custom Canvas bloom was tried and retired — the owner
 * read it as a gear.
 *
 * Static by design: the morph animation was preview-only evidence — an always-running
 * morph behind a static message would be gratuitous motion (guide §3).
 *
 * Accessibility: `contentDescription = null` keeps the mark decorative — TalkBack never
 * announces it; the headline text remains the accessible content of the empty state.
 */
@Composable
internal fun EmptyStateHero(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_reactum_flower),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary.copy(alpha = HERO_TINT_ALPHA),
        modifier = modifier.size(HERO_SIZE_DP.dp),
    )
}
