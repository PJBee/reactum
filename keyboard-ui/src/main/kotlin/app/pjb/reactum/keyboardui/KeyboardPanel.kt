package app.pjb.reactum.keyboardui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pjb.reactum.core.ImageMeta
import coil.compose.AsyncImage

/** Tonal cells in the loading skeleton. */
private const val SKELETON_CELL_COUNT = 12

/** Alpha of the grid under a preview overlay message (guide §7 disabled overlay). */
private const val OVERLAY_GRID_ALPHA = 0.4f

/**
 * Expressive keyboard surface (guide docs/ui-design.md): tinted container, chip row for tag
 * filtering (§1), fixed-column key-tap grid with built-in ripple press feedback (§3),
 * persistent disabled/empty messaging (§7), 48dp action targets (§8). Column count is
 * the user setting shared with the companion app's library grid (feature A); image tiles
 * are clipped to the small shape token (feature B, guide §4).
 *
 * Single source of truth for the IME ([showActionRow] = true) and the companion app's
 * keyboard preview ([showActionRow] = false + [overlayMessage], tiles inert). Image URIs
 * come from the caller (hexagonal port): the keyboard maps provider string ids, the app
 * maps its own library ids. [gridFillsHeight] picks the grid sizing per host: the IME's
 * wrap-content window wraps the grid up to [KEY_GRID_MAX_HEIGHT]; a fixed-height host
 * (the app preview) lets the grid fill the space above the chips bar. [navigationBarInset]
 * pads the content above the navigation bar: the IME window's bottom edge sits at the
 * screen bottom (under the system bar), while the app preview host already anchors the
 * panel above the nav area via its Scaffold.
 */
@Composable
@Suppress("LongMethod") // Compose surface: chips + grid + actions in one cohesive panel
fun KeyboardPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    gridColumns: Int,
    fieldState: FieldState = FieldState.AcceptsImages,
    loading: Boolean = false,
    showActionRow: Boolean = true,
    overlayMessage: String? = null,
    gridFillsHeight: Boolean = false,
    navigationBarInset: Boolean = false,
    imageUri: (ImageMeta) -> Uri,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    onBackspace: () -> Unit = {},
    onOpenApp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Smart-tag names for the chips' deeper tint (smart-tags design decision 9): union of the
    // criteria-driven names the provider attached to the visible rows.
    val smartTagNames =
        remember(images) {
            buildSet {
                images.forEach { addAll(it.smartTags) }
            }
        }
    MaterialTheme(
        colorScheme =
            if (isSystemInDarkTheme()) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            },
    ) {
        // One tonal step above the app canvas (surfaceContainerLow) so the panel
        // reads as its own surface (guide §2/§5 tonal roles); no card/border.
        // No navigation-bar inset on the Surface itself: the app host anchors the panel
        // above the nav area via its Scaffold (padding the Surface would strand a dead
        // band), and the IME host pads its content above the nav bar via
        // [navigationBarInset] — the IME window's bottom edge sits at the screen bottom,
        // under the system bar, so its content must avoid it.
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier =
                modifier
                    .fillMaxWidth(),
        ) {
            // Subtle margin around panel content.
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (navigationBarInset) {
                                Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            } else {
                                Modifier
                            },
                        ).padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                when {
                    fieldState == FieldState.Disabled -> {
                        Text(
                            text = stringResource(R.string.disabled_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .semantics { testTag = "disabled-message" },
                        )
                    }
                    !loading && images.isEmpty() -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.empty_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = onOpenApp,
                                modifier = Modifier.semantics { testTag = "open-app-empty" },
                            ) {
                                Icon(
                                    Icons.Filled.ExitToApp,
                                    contentDescription = stringResource(R.string.open_app),
                                )
                                Text(
                                    stringResource(R.string.open_app),
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    loading -> {
                        KeyboardSkeleton(
                            gridColumns = gridColumns,
                            modifier =
                                if (gridFillsHeight) {
                                    Modifier.weight(1f)
                                } else {
                                    Modifier.heightIn(max = KEY_GRID_MAX_HEIGHT)
                                },
                        )
                    }
                    else -> {
                        // Preview overlay: dimmed inert grid + centered message (guide §7).
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (gridFillsHeight) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.heightIn(max = KEY_GRID_MAX_HEIGHT)
                                        },
                                    ),
                        ) {
                            KeyboardGrid(
                                images = images,
                                onImageTap = onImageTap,
                                gridColumns = gridColumns,
                                imageUri = imageUri,
                                tilesEnabled = overlayMessage == null,
                                modifier =
                                    Modifier
                                        .heightIn(max = KEY_GRID_MAX_HEIGHT)
                                        .then(
                                            if (overlayMessage == null) {
                                                Modifier
                                            } else {
                                                Modifier.alpha(OVERLAY_GRID_ALPHA)
                                            },
                                        ),
                            )
                            if (overlayMessage != null) {
                                Text(
                                    text = overlayMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                        }
                    }
                }
                if (showActionRow) {
                    // Single bottom row: backspace left, tag chips center, open-app right.
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBackspace,
                            modifier = Modifier.semantics { testTag = "action-backspace" },
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = stringResource(R.string.action_backspace),
                            )
                        }
                        // Centered when the chips fit; the scrollable Row fills and starts left on overflow.
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            KeyboardTagChips(
                                tags = tags,
                                smartTags = smartTagNames,
                                activeTag = activeTag,
                                onTagSelected = onTagSelected,
                            )
                        }
                        IconButton(
                            onClick = onOpenApp,
                            modifier = Modifier.semantics { testTag = "action-open-app" },
                        ) {
                            Icon(
                                Icons.Filled.ExitToApp,
                                contentDescription = stringResource(R.string.open_app),
                            )
                        }
                    }
                } else {
                    // Chips-only bar: same centering/overflow rule, no action buttons.
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        KeyboardTagChips(
                            tags = tags,
                            smartTags = smartTagNames,
                            activeTag = activeTag,
                            onTagSelected = onTagSelected,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The IME window is wrap-content height: an unbounded (weighted) grid expands the window to
 * the full screen, hiding the action row behind the nav bar. Cap the grid so the panel wraps
 * to a keyboard-sized surface and scrolls beyond the cap.
 */
private val KEY_GRID_MAX_HEIGHT = 320.dp

/**
 * §1: tag filter chips — horizontally scrolling row, All chip clears. Smart-tag names
 * ([smartTags], criteria-driven) render with the deeper tertiary tint when selected
 * (smart-tags design decision 9), carry a decorative sparkle (AutoAwesome) identity icon
 * tinted by the chip's content color, and carry a `smart-tag-chip-$name` testTag; manual
 * chips keep the stable `tag-chip-$name` contract.
 */
@Composable
private fun KeyboardTagChips(
    tags: List<String>,
    smartTags: Set<String>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
) {
    Row(
        // Wrap-content so the parent Box can center it; fills+scrolls when it overflows.
        modifier =
            Modifier
                .semantics { testTag = "tag-chip-row" }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = activeTag == null,
            onClick = { onTagSelected(null) },
            label = { Text(stringResource(R.string.all_label)) },
        )
        tags.forEach { tag ->
            val smart = tag in smartTags
            FilterChip(
                selected = tag == activeTag,
                onClick = { onTagSelected(tag) },
                label = { Text(tag) },
                leadingIcon =
                    if (smart) {
                        {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .size(FilterChipDefaults.IconSize)
                                        .semantics { testTag = "smart-icon" },
                            )
                        }
                    } else {
                        null
                    },
                colors =
                    if (smart) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    },
                modifier =
                    Modifier.semantics {
                        testTag = if (smart) "smart-tag-chip-$tag" else "tag-chip-$tag"
                    },
            )
        }
    }
}

/**
 * Key-tap grid: list order IS display order; fixed [gridColumns] columns (user setting,
 * shared with the library screen); built-in ripple is the press feedback (§3); image tiles
 * clipped to the small shape token (feature B).
 */
@Composable
private fun KeyboardGrid(
    images: List<ImageMeta>,
    onImageTap: (ImageMeta) -> Unit,
    gridColumns: Int,
    imageUri: (ImageMeta) -> Uri,
    tilesEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(gridColumns),
        modifier = modifier.fillMaxWidth(),
        // Small breathing room between tiles; tiles stay square.
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        userScrollEnabled = true,
    ) {
        items(images, key = { it.refId }) { image ->
            Box(
                modifier =
                    Modifier
                        .aspectRatio(1f)
                        .clickable(enabled = tilesEnabled) { onImageTap(image) }
                        .semantics {
                            contentDescription = image.name
                            role = Role.Image
                        },
            ) {
                AsyncImage(
                    model = imageUri(image),
                    contentDescription = null,
                    imageLoader = ReactumImageLoader.get(LocalContext.current),
                    contentScale = ContentScale.Crop,
                    // Feature B: rounded image corners, same token as the library grid.
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(MaterialTheme.shapes.small),
                )
            }
        }
    }
}

/** Loading placeholder: 12 tonal cells in the same fixed columns (no network, provider-free path). */
@Composable
private fun KeyboardSkeleton(
    gridColumns: Int,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(gridColumns),
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { testTag = "grid-skeleton" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(SKELETON_CELL_COUNT) {
            Box(
                modifier =
                    Modifier
                        .aspectRatio(1f)
                        .padding(2.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(MaterialTheme.shapes.small)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            ),
                )
            }
        }
    }
}
