package app.pjb.reactum.keyboardui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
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
 * are clipped to the small shape token (feature B, guide §4). [gridLayout] is the seam
 * for the grid's layout/scroll axis: the default [KeyboardGridLayout.HorizontalRow] is the
 * settled sticker strip; [KeyboardGridLayout.VerticalGrid] is the retained alternative
 * path. No user-facing setting exists for it, and the strip ignores [gridColumns].
 *
 * Single source of truth for the IME ([showActionRow] = true) and the companion app's
 * keyboard preview (same surface, tiles inert, chips-only bar instead of the action row).
 * Image URIs come from the caller (hexagonal port): the keyboard maps provider string ids,
 * the app maps its own library ids. [gridFillsHeight] picks the grid sizing per host: the
 * IME's wrap-content window wraps the grid up to [KEY_GRID_MAX_HEIGHT]; a fixed-height host
 * (the app preview) lets the grid fill the space above the chips bar — the preview's
 * panel height derives from [KEYBOARD_PANEL_HEIGHT_DP], so the strip exactly fills the
 * area and the flag is a no-op there. [navigationBarInset] pads the content above the
 * navigation bar: the IME window's bottom edge sits at the screen bottom (under the
 * system bar), while the app preview host already anchors the panel above the nav area
 * via its Scaffold.
 */
@Composable
@Suppress("LongMethod") // Compose surface: chips + grid + actions in one cohesive panel
fun KeyboardPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    gridColumns: Int,
    gridLayout: KeyboardGridLayout = KeyboardGridLayout.HorizontalRow,
    fieldState: FieldState = FieldState.AcceptsImages,
    loading: Boolean = false,
    showActionRow: Boolean = true,
    overlayMessage: String? = null,
    gridFillsHeight: Boolean = false,
    navigationBarInset: Boolean = false,
    darkTheme: Boolean? = null,
    wallpaperColors: Boolean = false,
    imageUri: (ImageMeta) -> Uri,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    onBackspace: () -> Unit = {},
    onOpenApp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Smart-tag names for the chips' accent tint (color spec §4.5): union of the
    // criteria-driven names the provider attached to the visible rows.
    val smartTagNames =
        remember(images) {
            buildSet {
                images.forEach { addAll(it.smartTags) }
            }
        }
    MaterialTheme(colorScheme = panelColorScheme(darkTheme, wallpaperColors)) {
        // Same tonal role as the app canvas (`surfaceContainer`) — the panel blends
        // with the page by design and the drawer's continuous handle line carries
        // the silhouette (guide §2/§5; color spec §4.1); no card/border.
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
                            gridLayout = gridLayout,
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
                                gridLayout = gridLayout,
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
 * to a keyboard-sized surface and scrolls beyond the cap. Sized for the [VerticalGrid] path
 * (multi-row, scrolls); the default [HorizontalRow] strip is a single [HORIZONTAL_TILE_SIZE]
 * row, far below the cap, so it never clips — the cap only binds if a caller opts back into
 * the grid.
 */
private val KEY_GRID_MAX_HEIGHT = 320.dp

/**
 * Cell side of the [KeyboardGridLayout.HorizontalRow] sticker strip. 152dp = the strip
 * row of the 224dp total surface budget: [KEYBOARD_PANEL_HEIGHT_DP] (224) − column
 * vertical padding (16) − [CHIPS_BOX_HEIGHT] (56). Square tiles clear the 48dp minimum
 * tap target (guide §8) with margin; aspect and clip behavior are unchanged from the
 * earlier 88dp strip.
 */
private val HORIZONTAL_TILE_SIZE = 152.dp

/**
 * Chips box height inside the bottom row: 4dp chip padding x2 + the 48dp FilterChip
 * (M3 chip container height) = 56dp — the row's tallest child (the 48dp IconButton
 * minimum target is shorter), so the action row / chips-only bar measures 56dp.
 */
private val CHIPS_BOX_HEIGHT = 8.dp + 48.dp

/**
 * Content height of the shipping IME surface with the panel's defaults — the single
 * source of truth for "keyboard height". Formula: column vertical padding (8dp top +
 * 8dp bottom = 16dp) + the HorizontalRow strip (one [HORIZONTAL_TILE_SIZE] = 152dp row,
 * any image count) + the bottom row ([CHIPS_BOX_HEIGHT] = 56dp, the chips box
 * dominating the 48dp icon-button targets) = 224dp, the user's 2026-12-27 decision
 * (one row of 152dp square tiles; replaces the 88dp/160dp strip of commit 5cf88d9).
 * Excludes [KeyboardPanel.navigationBarInset]: the
 * inset is host chrome — the IME window sits under the system nav bar and pads
 * itself, while the app preview anchors above the nav area via its own Scaffold. The
 * app's preview drawer derives its panel height from this constant
 * ([app.pjb.reactum.ui.preview.PreviewSheet]'s PREVIEW_PANEL_DP); the drift-guard
 * pair (KeyboardPanelTest.renderedSurfaceHeightMatchesKeyboardHeightConstant +
 * PreviewPanelTest.previewPanelHeightEqualsRealKeyboardHeight) fails if the IME
 * surface changes without the constant following.
 */
val KEYBOARD_PANEL_HEIGHT_DP = 16.dp + HORIZONTAL_TILE_SIZE + CHIPS_BOX_HEIGHT

/**
 * Panel color scheme. ThemeMode seam (mvp-report gap 4): hosts that know the user's
 * theme setting (IME service via the provider settings query, app preview via
 * SettingsRepository) pass the resolved dark flag; null keeps the system default.
 * [wallpaperColors] is the Material You opt-in ("Wallpaper colors" setting): true →
 * dynamic scheme, false (default) → the Reactum brand palette ([BrandPalette] P1).
 */
@Composable
private fun panelColorScheme(
    darkTheme: Boolean?,
    wallpaperColors: Boolean,
): ColorScheme =
    when {
        wallpaperColors && (darkTheme ?: isSystemInDarkTheme()) -> dynamicDarkColorScheme(LocalContext.current)
        wallpaperColors -> dynamicLightColorScheme(LocalContext.current)
        darkTheme ?: isSystemInDarkTheme() -> BrandPalette.dark
        else -> BrandPalette.light
    }

/**
 * §1: tag filter chips — horizontally scrolling row, All chip clears. Emphasis follows
 * variant C (planning/color-contrast-spec.md §4.4/§4.5): selected chips carry a solid
 * accent fill — ordinary `primary`/`onPrimary`, smart ([smartTags], criteria-driven)
 * `tertiary`/`onTertiary` — while unselected chips keep the 1.5.0 defaults except the
 * border, which uses `outline` (§4.10). Smart tags carry a decorative sparkle (AutoAwesome)
 * identity icon tinted by the chip's content color and a `smart-tag-chip-$name` testTag;
 * manual chips keep the stable `tag-chip-$name` contract.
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
            shapes = ExpressiveChipShapes,
            border = chipBorder(selected = activeTag == null),
            colors = chipColors(smart = false),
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
                shapes = ExpressiveChipShapes,
                border = chipBorder(selected = tag == activeTag),
                colors = chipColors(smart = smart),
                modifier =
                    Modifier.semantics {
                        testTag = if (smart) "smart-tag-chip-$tag" else "tag-chip-$tag"
                    },
            )
        }
    }
}

/**
 * Variant C chip emphasis (planning/color-contrast-spec.md §4.4/§4.5): selected chips carry
 * a solid accent fill — ordinary `primary`/`onPrimary`, smart `tertiary`/`onTertiary` — with
 * the leading icon tinted to match (fixes the 1.5.0 mismatch where a selected smart chip's
 * icon was `onSecondaryContainer` on a `tertiaryContainer` fill).
 */
@Composable
private fun chipColors(smart: Boolean): SelectableChipColors =
    if (smart) {
        FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.tertiary,
            selectedLabelColor = MaterialTheme.colorScheme.onTertiary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiary,
        )
    } else {
        FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        )
    }

/**
 * Unselected border override (§4.10): explicit `outline` instead of the 1.5.0 default
 * `outlineVariant`, which fails the 3:1 control-boundary floor against the panel. Selected
 * and disabled borders keep the component defaults (transparent / faint).
 */
@Composable
private fun chipBorder(selected: Boolean): BorderStroke =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = MaterialTheme.colorScheme.outline,
    )

/**
 * Key-tap grid: list order IS display order; layout/scroll axis is [gridLayout] (the seam
 * for an orientation flip; the default [KeyboardGridLayout.HorizontalRow] is the sticker
 * strip and ignores [gridColumns]; [KeyboardGridLayout.VerticalGrid] keeps fixed
 * [gridColumns] columns — user setting shared with the library screen); built-in ripple is
 * the press feedback (§3); image tiles clipped to the small shape token (feature B).
 */
@Composable
private fun KeyboardGrid(
    images: List<ImageMeta>,
    onImageTap: (ImageMeta) -> Unit,
    gridColumns: Int,
    gridLayout: KeyboardGridLayout,
    imageUri: (ImageMeta) -> Uri,
    tilesEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    when (gridLayout) {
        KeyboardGridLayout.VerticalGrid ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = modifier.fillMaxWidth(),
                // Small breathing room between tiles; tiles stay square.
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                userScrollEnabled = true,
            ) {
                items(images, key = { it.refId }) { image ->
                    KeyboardTile(
                        image = image,
                        imageUri = imageUri,
                        tilesEnabled = tilesEnabled,
                        onImageTap = onImageTap,
                        // Square cell sized by the fixed column width.
                        sizing = Modifier.aspectRatio(1f),
                    )
                }
            }

        KeyboardGridLayout.HorizontalRow ->
            LazyRow(
                modifier = modifier.fillMaxWidth(),
                // Small breathing room between tiles; tiles stay square.
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                userScrollEnabled = true,
            ) {
                items(images, key = { it.refId }) { image ->
                    KeyboardTile(
                        image = image,
                        imageUri = imageUri,
                        tilesEnabled = tilesEnabled,
                        onImageTap = onImageTap,
                        // Fixed-size sticker cells; LazyRow scrolls horizontally.
                        sizing = Modifier.size(HORIZONTAL_TILE_SIZE),
                    )
                }
            }
    }
}

/**
 * One image cell: built-in ripple press feedback (§3), image name as content description,
 * image clipped to the small shape token (feature B). [sizing] carries the per-layout cell
 * geometry (square-by-column vs fixed sticker size).
 */
@Composable
private fun KeyboardTile(
    image: ImageMeta,
    imageUri: (ImageMeta) -> Uri,
    tilesEnabled: Boolean,
    onImageTap: (ImageMeta) -> Unit,
    sizing: Modifier,
) {
    Box(
        modifier =
            sizing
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

/** Loading placeholder: 12 tonal cells in the grid's layout (no network, provider-free path). */
@Composable
private fun KeyboardSkeleton(
    gridColumns: Int,
    gridLayout: KeyboardGridLayout,
    modifier: Modifier = Modifier,
) {
    val skeletonModifier =
        modifier
            .fillMaxWidth()
            .semantics { testTag = "grid-skeleton" }
    when (gridLayout) {
        KeyboardGridLayout.VerticalGrid ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = skeletonModifier,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(SKELETON_CELL_COUNT) {
                    SkeletonCell(Modifier.aspectRatio(1f).padding(2.dp))
                }
            }

        KeyboardGridLayout.HorizontalRow ->
            LazyRow(
                modifier = skeletonModifier,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(SKELETON_CELL_COUNT) {
                    SkeletonCell(Modifier.size(HORIZONTAL_TILE_SIZE).padding(2.dp))
                }
            }
    }
}

/** One tonal placeholder cell; [sizing] carries the per-layout cell geometry. */
@Composable
private fun SkeletonCell(sizing: Modifier) {
    Box(modifier = sizing) {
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
