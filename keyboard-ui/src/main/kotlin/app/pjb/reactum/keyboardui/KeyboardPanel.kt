package app.pjb.reactum.keyboardui

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.KeyboardAlt
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pjb.reactum.core.ImageMeta
import coil3.compose.AsyncImage

/** Tonal cells in the loading skeleton. */
private const val SKELETON_CELL_COUNT = 12

/** Alpha of the grid under a preview overlay message (guide §7 disabled overlay). */
private const val OVERLAY_GRID_ALPHA = 0.4f

/**
 * Expressive keyboard surface (guide docs/ui-design.md): tinted container, chip row for tag
 * filtering (§1), horizontal sticker-strip key grid with built-in ripple press
 * feedback (§3), persistent disabled/empty messaging (§7), 48dp action targets (§8).
 * Image tiles are clipped to the small shape token (feature B, guide §4). The strip is
 * the settled layout; [gridColumns] is kept for the companion app's preview parity and
 * the planned two-row layout, and is not consumed here.
 *
 * Single source of truth for the IME ([showActionRow] = true) and the companion app's
 * keyboard preview (same surface, tiles inert, chips-only bar instead of the action row).
 * Image URIs come from the caller (hexagonal port): the keyboard maps provider string ids,
 * the app maps its own library ids. [gridFillsHeight] picks the grid sizing per host: the
 * IME's wrap-content window wraps the grid to its exact slot height ([keyboardGridHeight]);
 * a fixed-height host (the app preview) lets the grid fill the space above the chips bar —
 * the preview's
 * panel height derives from [keyboardSurfaceHeight] at the user's size step, so the
 * strip exactly fills the area and the flag is a no-op there. [navigationBarInset] pads
 * the content above the navigation bar: the IME window's bottom edge sits at the screen
 * bottom (under the system bar), while the app preview host already anchors the panel
 * above the nav area via its Scaffold.
 */
@Composable
@Suppress("LongMethod") // Compose surface: chips + grid + actions in one cohesive panel
fun KeyboardPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    gridColumns: Int,
    /**
     * Keyboard-size step (2026-12-27 decision): 0 = Short … 3 = Tall, default
     * [KEYBOARD_HEIGHT_STEP_DEFAULT]. Drives the derived strip geometry
     * ([keyboardTileSize] / [keyboardSurfaceHeight]).
     */
    keyboardHeightStep: Int = KEYBOARD_HEIGHT_STEP_DEFAULT,
    /**
     * Grid row count (TODO item 1): 1 = the settled single row, 2 = two-row
     * column-major grid (same tile size, one tile + 4dp gap taller). Default
     * [KEYBOARD_ROWS_DEFAULT]; the Settings Rows control drives it.
     */
    rows: Int = KEYBOARD_ROWS_DEFAULT,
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
    onOpenApp: () -> Unit = {},
    /** "Hide keyboard" action button TAP: retract the IME without clearing focus. */
    onHideKeyboard: () -> Unit = {},
    /** "Previous keyboard" button TAP: switch back to the previously used input method. */
    onPreviousKeyboard: () -> Unit = {},
    /** "Previous keyboard" button LONG-PRESS: open the system input-method picker. */
    onShowImePicker: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Derived strip geometry (2026-12-27 decision): tile size from the user's size step
    // and the CURRENT screen width; the 45% cap uses the current window height so it
    // tracks split-screen/rotation instead of a baked constant.
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.toFloat()
    // The 45% window clamp rides on the TILE (keyboardTileSizeCapped), never on a
    // Column height cap: a column cap clips the chips row once the cap binds.
    val tileSize =
        keyboardTileSizeCapped(
            keyboardHeightStep,
            screenWidthDp,
            configuration.screenHeightDp.toFloat(),
            rows,
        )
    // Shared slot-height helper: fixed-height slots (disabled/loading/overlay) reserve
    // the same area the grid occupies, rows-aware.
    val gridSlotHeight = keyboardGridHeight(tileSize, rows)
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
            // Vertical margin only (2026-12-31): the image strip is FULL-BLEED to the
            // physical screen edge (contentPadding on its LazyRow restores the resting
            // inset), so every other child carries its own horizontal inset and rests
            // exactly where it did under the old panel-wide gutter.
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
                        ).padding(vertical = 8.dp),
            ) {
                when {
                    fieldState == FieldState.Disabled -> {
                        // Same slot the grid strip would occupy (guide §7): the message
                        // centers in it (h+v) and the panel keeps the keyboard's height
                        // instead of collapsing to a thin left-aligned band.
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .semantics { testTag = "disabled-slot" }
                                    .then(
                                        if (gridFillsHeight) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.height(gridSlotHeight)
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.disabled_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .padding(horizontal = 16.dp)
                                        .semantics { testTag = "disabled-message" },
                            )
                        }
                    }
                    !loading && images.isEmpty() -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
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
                                    painterResource(R.drawable.ic_reactum_flower),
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
                            tileSize = tileSize,
                            rows = rows,
                            modifier =
                                if (gridFillsHeight) {
                                    Modifier.weight(1f).padding(horizontal = 8.dp)
                                } else {
                                    // Wrap-content hosts (IME): size the slot to the strip
                                    // rows; a scrollable viewport given a bounded max FILLS it,
                                    // so heightIn(max) would reserve the whole cap as blank space.
                                    Modifier.height(gridSlotHeight).padding(horizontal = 8.dp)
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
                                            Modifier.height(gridSlotHeight)
                                        },
                                    ),
                        ) {
                            KeyboardGrid(
                                images = images,
                                onImageTap = onImageTap,
                                onOpenApp = onOpenApp,
                                tileSize = tileSize,
                                rows = rows,
                                imageUri = imageUri,
                                tilesEnabled = overlayMessage == null,
                                modifier =
                                    if (overlayMessage == null) {
                                        Modifier
                                    } else {
                                        Modifier.alpha(OVERLAY_GRID_ALPHA)
                                    },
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
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                    ) {
                        KeyboardActionRow(
                            tags = tags,
                            smartTags = smartTagNames,
                            activeTag = activeTag,
                            onTagSelected = onTagSelected,
                            onHideKeyboard = onHideKeyboard,
                            onPreviousKeyboard = onPreviousKeyboard,
                            onShowImePicker = onShowImePicker,
                        )
                    }
                } else {
                    // Chips-only bar: same centering/overflow rule, no action buttons
                    // (and no edge fades — nothing occludes the chips on either side).
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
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
 * IME action row (guide §8, 48dp targets): hide-keyboard left, tag chips center,
 * previous-keyboard right — the real-keyboard surface only; the app preview uses the
 * chips-only bar. Owner decision (2026-12-31, TODO item 5): the left seat is the
 * hide-keyboard button (opening the app moved to the scroller's Open Reactum tile).
 */
@Composable
@Suppress("LongMethod") // Compose row: two buttons + chip viewport + two animated edge fades
private fun KeyboardActionRow(
    tags: List<String>,
    smartTags: Set<String>,
    activeTag: String?,
    onTagSelected: (String?) -> Unit,
    onHideKeyboard: () -> Unit,
    onPreviousKeyboard: () -> Unit,
    onShowImePicker: () -> Unit,
) {
    // IntrinsicSize.Min: the edge-fade overlay boxes must size to the CHIP row's height
    // (library-screen parity) — against the panel Column's remaining-space constraint
    // fillMaxHeight children would stretch the row and push the grid up; against the
    // 48dp buttons they match, since the chip row is the tallest child either way.
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onHideKeyboard,
            modifier = Modifier.semantics { testTag = "action-hide-keyboard" },
        ) {
            // Owner (2026-12-31): only ONE keyboard glyph in the action row (previous-
            // keyboard keeps KeyboardAlt); the hide seat uses a clean outlined chevron-
            // down (expand_more, verified in the resolved material-icons-extended artifact).
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = stringResource(R.string.hide_keyboard),
            )
        }
        // Centered when the chips fit; the scrollable Row fills and starts left on overflow.
        // Scroll state is hoisted so the edge fades can read where more chips hide (see
        // [HorizontalScrollEdgeFades]).
        val chipScrollState = rememberScrollState()
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            KeyboardTagChips(
                tags = tags,
                smartTags = smartTags,
                activeTag = activeTag,
                onTagSelected = onTagSelected,
                scrollState = chipScrollState,
            )
            HorizontalScrollEdgeFades(
                chipScrollState.canScrollForward,
                endTestTag = "tag-fade-end",
            )
        }
        PreviousKeyboardButton(
            onPreviousKeyboard = onPreviousKeyboard,
            onShowImePicker = onShowImePicker,
        )
    }
}

/**
 * "Previous keyboard" action button (TODO item 5): tap switches back to the previously used
 * input method, long-press opens the system input-method picker. Replicates the standard
 * [IconButton] seat — same geometry chain as material3 1.5.0's `IconButtonImpl` (48dp minimum
 * interactive target, `smallContainerSize` container, `standardShape` circular clip, circular
 * ripple; the standard button's transparent container and LocalContentColor icon tint are
 * the defaults here, so no background/content-color provision is needed) — but built on
 * [combinedClickable] so ONE semantics node carries both the tap and long-press actions with
 * distinct accessibility labels (material3's IconButton has no long-press overload).
 */
@Composable
private fun PreviousKeyboardButton(
    onPreviousKeyboard: () -> Unit,
    onShowImePicker: () -> Unit,
) {
    val shape = IconButtonDefaults.standardShape
    // The indication-carrying combinedClickable overload requires an explicit interaction
    // source (IconButtonImpl hoists one the same way for its ripple).
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .semantics { testTag = "action-previous-keyboard" }
                .minimumInteractiveComponentSize()
                .size(IconButtonDefaults.smallContainerSize())
                .clip(shape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    onClick = onPreviousKeyboard,
                    onLongClick = onShowImePicker,
                    onClickLabel = stringResource(R.string.action_previous_keyboard_tap),
                    onLongClickLabel = stringResource(R.string.action_previous_keyboard_long_press),
                    role = Role.Button,
                    indication = ripple(focusRingShape = shape),
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            // Outlined weight (2026-12-27 decision): matches the backspace/flower
            // weight; keyboard_alt (keyboard with a raised key) reads as keyboard
            // switch — the artifact has no dedicated keyboard-switch glyph.
            Icons.Outlined.KeyboardAlt,
            contentDescription = stringResource(R.string.action_previous_keyboard),
        )
    }
}

/**
 * Key-tap grid: list order IS display order; the grid is a single horizontally scrolling
 * row of derived-size sticker tiles; built-in ripple is the press feedback (§3); image
 * tiles clipped to the small shape token (feature B); soft trailing edge fade where content
 * hides ahead, shared with the chip viewport ([HorizontalScrollEdgeFades]).
 */
@Composable
private fun KeyboardGrid(
    images: List<ImageMeta>,
    onImageTap: (ImageMeta) -> Unit,
    onOpenApp: () -> Unit,
    tileSize: Dp,
    rows: Int,
    imageUri: (ImageMeta) -> Uri,
    tilesEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    // Scroll state hoisted so the edge fades can read where more tiles hide (same
    // dynamic rule as the chip viewport; TODO item 5, 2026-12-29).
    val gridScrollState = rememberLazyListState()
    // Column-major sequence (TODO item 1): images then the Open Reactum tile as one
    // index sequence, chunked into columns of [rows] filled top→bottom — index 0 top-
    // left, 1 bottom-left, 2 top of the next column, …; the sequence item count decides
    // the Open tile's seat (odd count: bottom cell of the last column, even: a new
    // column alone). One row degenerates to the settled single-row strip.
    val cellSizing = Modifier.size(width = tileSize, height = tileSize / KEYBOARD_TILE_ASPECT)
    val columns =
        remember(images, rows) {
            val sequence =
                List<ImageMeta?>(images.size) { images[it] } + null
            sequence.chunked(rows.coerceIn(KEYBOARD_ROWS_MIN, KEYBOARD_ROWS_MAX))
        }
    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = gridScrollState,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { testTag = "image-row" },
            // Full-bleed viewport (2026-12-31): no horizontal gutter on the strip, so
            // scrolling tiles travel edge-to-edge under the trailing fade; contentPadding
            // restores the resting 8dp inset of the first/last tile (mirrors in RTL).
            contentPadding = PaddingValues(horizontal = 8.dp),
            // Small breathing room between tiles/columns; tiles stay square.
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            userScrollEnabled = true,
        ) {
            items(columns.size) { column ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (cell in columns[column]) {
                        if (cell == null) {
                            // "Open Reactum" tile (TODO item 4, owner-approved 2026-12-31):
                            // the sequence's last item, so column-major chunking places it
                            // exactly where the spec puts it (bottom cell of the last column
                            // on odd counts, a new column alone on even counts). The grid only
                            // renders with >=1 image, so empty/filtered-zero keep the
                            // empty-state CTA and loading/Disabled never show it.
                            OpenAppTile(
                                tilesEnabled = tilesEnabled,
                                onOpenApp = onOpenApp,
                                tileSize = tileSize,
                                sizing = cellSizing,
                            )
                        } else {
                            KeyboardTile(
                                image = cell,
                                imageUri = imageUri,
                                tilesEnabled = tilesEnabled,
                                onImageTap = onImageTap,
                                // Derived sticker cells (2026-12-27 decision); LazyRow
                                // scrolls horizontally. Height = width / ASPECT (square today).
                                sizing = cellSizing,
                            )
                        }
                    }
                }
            }
        }
        HorizontalScrollEdgeFades(
            gridScrollState.canScrollForward,
            endTestTag = "grid-fade-end",
        )
    }
}

/**
 * One image cell: built-in ripple press feedback (§3), image name as content description,
 * image clipped to the small shape token (feature B). [sizing] carries the cell geometry.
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

/**
 * "Open Reactum" action tile (TODO item 4): tonal surfaceContainerHighest cell with the
 * flower mark and a centered label — opens the app's Library screen, inserts nothing.
 * Same square cell geometry/radius/gap as image tiles; inert while overlay-disabled.
 * Content sizing scales with [tileSize] (owner report 2027-01-01, fix 2027-01-02): a
 * fixed 24dp mark + 11sp label read as a tiny stamp in a Tall square — the mark now
 * fills the height left above the label (capped to [OPEN_TILE_MARK_WIDTH_FRACTION] of
 * the inner width) and the label scales 11..16sp via the shared geometry helpers.
 */
@Composable
private fun OpenAppTile(
    tilesEnabled: Boolean,
    onOpenApp: () -> Unit,
    tileSize: Dp,
    sizing: Modifier,
) {
    // stringResource must run in composable context, not inside the semantics lambda.
    val label = stringResource(R.string.open_app)
    val labelFontSize = openTileLabelFontSizeSp(tileSize.value).sp
    val labelStyle =
        MaterialTheme.typography.labelSmall.copy(
            fontSize = labelFontSize,
            lineHeight = labelFontSize * OPEN_TILE_LABEL_LINE_HEIGHT_RATIO,
        )
    Box(
        modifier =
            sizing
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(enabled = tilesEnabled, onClick = onOpenApp)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                    testTag = "open-app-tile"
                },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(OPEN_TILE_CONTENT_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Weighted slot: the label is measured first, the mark takes the remaining
            // height as a square capped to the inner-width fraction — so the flower grows
            // with the tile but yields space to the label at large font scales instead of
            // clipping it (Text keeps maxLines 2 + ellipsis as the safety net).
            BoxWithConstraints(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val markSide = minOf(maxWidth.value * OPEN_TILE_MARK_WIDTH_FRACTION, maxHeight.value).dp
                Image(
                    painter = painterResource(R.drawable.ic_reactum_flower),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant),
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .size(markSide)
                            .semantics { testTag = "open-app-mark" },
                )
            }
            Spacer(Modifier.height(openTileGapDp(tileSize.value).dp))
            Text(
                text = label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                // Two lines keep the full label visible at the Short step's tile width;
                // ellipsis is the safety net for extreme font scales.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Loading placeholder: [SKELETON_CELL_COUNT] tonal cells in the grid's layout (no
 * network, provider-free path), chunked column-major like the live grid so the
 * skeleton reserves the exact two-row column area (owner spec: loading shows two rows).
 */
@Composable
private fun KeyboardSkeleton(
    tileSize: Dp,
    rows: Int,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { testTag = "grid-skeleton" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(keyboardColumnCount(SKELETON_CELL_COUNT, rows)) { column ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (index in column * rows until minOf((column + 1) * rows, SKELETON_CELL_COUNT)) {
                    SkeletonCell(
                        Modifier
                            .size(width = tileSize, height = tileSize / KEYBOARD_TILE_ASPECT)
                            .padding(2.dp),
                    )
                }
            }
        }
    }
}

/** One tonal placeholder cell; [sizing] carries the cell geometry. */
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
