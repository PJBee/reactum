package app.pjb.reactum.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.prefs.GRID_COLUMN_OPTIONS
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.data.seed.DebugSeeder
import app.pjb.reactum.ui.preview.PreviewDismissLayer
import app.pjb.reactum.ui.preview.PreviewSheet
import app.pjb.reactum.ui.theme.darkOrNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin
import java.text.NumberFormat
import kotlin.math.roundToInt

// 48dp = M3 minimum interactive size. One-digit buttons paint only ~40dp wide, so
// without this floor the touch-target reserve shows up as extra gap between buttons.
private val GridColumnButtonMinWidth = 48.dp

/** Gap between the keyboard-size slider and its Short/Tall endpoint labels. */
private val KeyboardSizeLabelGap = 8.dp

/** Slider-row share of the keyboard-size row: the text column keeps 1.0, the slider gets 1.4. */
private const val KEYBOARD_SIZE_SLIDER_WEIGHT = 1.4f

/** Selectable keyboard grid row counts (TODO item 1): one row, or the two-row grid. */
private val KEYBOARD_ROWS_OPTIONS = listOf(1, 2)

/** Bottom content clearance for the preview drawer's collapsed handle strip: the strip is
 *  [app.pjb.reactum.ui.preview.HANDLE_STRIP_DP] = 48dp tall, so an exactly-48dp scroll
 *  margin lets a scrolled-to-bottom row sit flush above the strip — never under it. */
private val PreviewStripClearance = 48.dp

/**
 * Settings on the per-row card pattern measured from System Settings / Google Photos
 * (tmp/settings-row-spec.md): each row is its own rounded Surface card on the tinted
 * canvas, ~2dp canvas-colored gaps between cards, section labels OUTSIDE the cards on
 * the canvas between groups — separation reads as shape/edge, not hairlines. Cards in a
 * connected group square their gap-facing corners ([SettingsCardCorner]) so the group
 * reads as one rounded rectangle split by the hairline gaps. Connected ToggleButton
 * theme group with local standard() motion (§1/§3), rect-morph import-mode dialog that
 * grows from its row card (§1; hand-rolled morph — see [ShareModeDialog]), snackbar
 * seed feedback (§7).
 * TestTags and persistence semantics are the carry-over contract.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Suppress("LongMethod", "CyclomaticComplexMethod") // Compose surface: cohesive settings form by design
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenKeyboardTest: () -> Unit = {},
) {
    val activity = checkNotNull(LocalActivity.current)
    val koin = activity.getKoin()
    val seedScope = rememberCoroutineScope()
    val viewModel: SettingsViewModel =
        viewModel(
            factory =
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        SettingsViewModel(koin.get(), koin.get()) as T
                },
        )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val backup = rememberLibraryBackup(activity)
    var shareDialogOpen by remember { mutableStateOf(false) }
    // The dialog overlay stays composed while the exit morph plays, so dismissal
    // morphs back into the row card instead of popping out; dropped once the
    // reverse morph completes ([ShareModeDialog] reports via onExitComplete).
    var shareDialogHosted by remember { mutableStateOf(false) }
    // On-screen rect of the share row card (root coords): the morph origin the
    // dialog surface grows from (and shrinks back into on dismiss).
    var shareRowBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(shareDialogOpen) {
        if (shareDialogOpen) shareDialogHosted = true
    }

    // Live preview drawer (2026-12-27 request): the SAME persisted previewExpanded state
    // and the SAME PreviewSheet as Library — expand here, Library opens expanded, and the
    // settings controls (theme, Material You, grid columns, keyboard size) move the preview
    // live while it is open. Back collapses the drawer before popping to Library.
    val previewExpanded = settings.previewExpanded
    val previewTags by viewModel.previewTags.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val expandPreview: () -> Unit = { scope.launch { viewModel.setPreviewExpanded(true) } }
    val collapsePreview: () -> Unit = { scope.launch { viewModel.setPreviewExpanded(false) } }
    BackHandler(enabled = previewExpanded) { collapsePreview() }

    // One unselected-affordance pattern for every selection group below (theme, grid
    // columns): the UNSELECTED button carries a tonal container (secondaryContainer)
    // so it reads as a button on the tinted card instead of floating text; checked
    // keeps M3's default primary fill, so selected/unselected contrast at a glance.
    // Semantic roles only; checked colors left at defaults.
    val toggleColors =
        ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )

    Scaffold(
        // Variant C §2: page canvas and the large bar share surfaceContainer (seamless);
        // surfaceBright cards lift off the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                // Variant C §4.8: resting bar color = page canvas (seamless).
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                title = {
                    Text(
                        stringResource(R.string.action_settings),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize(),
        ) {
            // Invisible dismiss layer (shared with Library's preview), composed BELOW the
            // content so interactive controls and scroll gestures win over it: taps that
            // land on nothing interactive fall through to it and collapse the drawer
            // through the committed path. Gated on the COMMITTED state only (not mid-drag):
            // the sheet's own drag must win.
            PreviewDismissLayer(
                active = previewExpanded,
                onDismiss = collapsePreview,
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .semantics { testTag = "settings-screen" }
                        // Bottom clearance for the preview handle strip (48dp, collapsed
                        // state): a scrolled-to-bottom row must not sit under the strip —
                        // the strip overlays only this band, so the footer can always be
                        // scrolled fully clear of it.
                        .padding(
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = PreviewStripClearance,
                            ),
                        ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SectionHeader(stringResource(R.string.settings_section_appearance))
                // Appearance = connected three-row group (Theme + Material You + Grid
                // columns, 2026-12-27 reorder): First/Middle/Last square the gap-facing
                // corners so the trio reads as one rounded rectangle split by 2dp seams.
                SettingsRow(corner = SettingsCardCorner.First) {
                    RowText(headline = stringResource(R.string.theme_title))
                    // §1: connected ToggleButton group for 3 fixed options; §3: local
                    // standard() motion damps the expressive shape-morph overshoot.
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme,
                        motionScheme = MotionScheme.standard(),
                        shapes = MaterialTheme.shapes,
                        typography = MaterialTheme.typography,
                    ) {
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(
                                    ButtonGroupDefaults.ConnectedSpaceBetween,
                                ),
                        ) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                ToggleButton(
                                    checked = settings.theme == mode,
                                    onCheckedChange = { viewModel.setTheme(mode) },
                                    colors = toggleColors,
                                    shapes =
                                        when (index) {
                                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            ThemeMode.entries.lastIndex ->
                                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                                            else ->
                                                ButtonGroupDefaults.connectedMiddleButtonShapes()
                                        },
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .semantics {
                                                testTag = "theme-${mode.name.lowercase()}"
                                                role = Role.RadioButton
                                            },
                                ) {
                                    Text(stringResource(mode.labelRes()))
                                }
                            }
                        }
                    }
                }
                // Material You opt-in: ON = dynamic wallpaper colors, OFF (default) =
                // Reactum brand palette (BrandPalette P1; planning/color-palette-proposals.md).
                SettingsRow(corner = SettingsCardCorner.Middle) {
                    RowText(
                        headline = stringResource(R.string.wallpaper_colors_title),
                        supporting = stringResource(R.string.wallpaper_colors_supporting),
                    )
                    Switch(
                        checked = settings.wallpaperColors,
                        onCheckedChange = { viewModel.setWallpaperColors(it) },
                        modifier =
                            Modifier.semantics {
                                testTag = "wallpaper-colors-switch"
                            },
                    )
                }
                SettingsRow(corner = SettingsCardCorner.Last) {
                    RowText(headline = stringResource(R.string.grid_columns_title))
                    // §1: connected ToggleButton group for the fixed column counts (feature A);
                    // same damped standard() motion as the theme row (§3).
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme,
                        motionScheme = MotionScheme.standard(),
                        shapes = MaterialTheme.shapes,
                        typography = MaterialTheme.typography,
                    ) {
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(
                                    ButtonGroupDefaults.ConnectedSpaceBetween,
                                ),
                        ) {
                            GRID_COLUMN_OPTIONS.forEachIndexed { index, columns ->
                                ToggleButton(
                                    checked = settings.gridColumns == columns,
                                    onCheckedChange = { viewModel.setGridColumns(columns) },
                                    colors = toggleColors,
                                    shapes =
                                        when (index) {
                                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            GRID_COLUMN_OPTIONS.lastIndex ->
                                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                                            else ->
                                                ButtonGroupDefaults.connectedMiddleButtonShapes()
                                        },
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .widthIn(min = GridColumnButtonMinWidth)
                                            .semantics {
                                                testTag = "grid-columns-$columns"
                                                role = Role.RadioButton
                                            },
                                ) {
                                    Text(NumberFormat.getIntegerInstance().format(columns))
                                }
                            }
                        }
                    }
                }

                // Keyboard-size section (2026-12-27 decision, reversed by user: sits ABOVE
                // the Developer block): stepped slider over the four settled size steps
                // (0 = Short … 3 = Tall, default 2). Material3 Slider with steps = 2 over
                // 0f..3f yields exactly 4 endpoint-inclusive stops (resolved 1.5.0:
                // tickFractions = steps + 2 ticks at i/(steps+1)). The step feeds the
                // provider settings query → IME derived strip geometry; the preview drawer
                // derives from the same function, so preview == IME. The old "below
                // Developer" placement only existed to keep the debug seed switch clear of
                // the bottom snackbar band; with the footer below it, the seed row is no
                // longer the last row, and the seed test scrolls the row into view before
                // tapping.
                SectionHeader(stringResource(R.string.settings_section_keyboard))
                SettingsRow {
                    RowText(headline = stringResource(R.string.keyboard_size_title))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KeyboardSizeLabelGap),
                        modifier = Modifier.weight(KEYBOARD_SIZE_SLIDER_WEIGHT),
                    ) {
                        Text(
                            stringResource(R.string.keyboard_size_short),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // rememberSliderState(initialValue, steps, trackRange): 4 stops
                        // total — steps counts values BETWEEN the endpoints, so 2
                        // intermediate stops + 2 endpoints = 4 (0, 1, 2, 3).
                        val sliderState =
                            rememberSliderState(settings.keyboardHeightStep.toFloat(), 2, 0f..3f)
                        // DataStore is the source of truth: an out-of-band write (another
                        // surface, restored backup) must move the thumb too.
                        LaunchedEffect(settings.keyboardHeightStep) {
                            sliderState.value = settings.keyboardHeightStep.toFloat()
                        }
                        Slider(
                            state = sliderState,
                            onValueChange = { viewModel.setKeyboardHeightStep(it.roundToInt()) },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .semantics { testTag = "keyboard-height-step" },
                        )
                        Text(
                            stringResource(R.string.keyboard_size_tall),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Rows control (TODO item 1, owner-approved 2027-01-01): connected 1/2
                // ToggleButton group driving the keyboard grid row count; radio semantics
                // like the theme/grid groups. Independent of the size slider above —
                // rows=2 keeps the tile size and grows the height by one tile + gap.
                SettingsRow {
                    RowText(headline = stringResource(R.string.keyboard_rows_title))
                    // §1: connected ToggleButton group for 1/2 rows; §1/§2: seam =
                    // ButtonGroupDefaults.ConnectedSpaceBetween (2dp hairline), same as
                    // the Theme/Grid groups — an oversized gap breaks the connected-pill
                    // silhouette. §3: local standard() motion damps the expressive
                    // shape-morph overshoot.
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme,
                        motionScheme = MotionScheme.standard(),
                        shapes = MaterialTheme.shapes,
                        typography = MaterialTheme.typography,
                    ) {
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(
                                    ButtonGroupDefaults.ConnectedSpaceBetween,
                                ),
                        ) {
                            KEYBOARD_ROWS_OPTIONS.forEachIndexed { index, rows ->
                                ToggleButton(
                                    checked = settings.keyboardRows == rows,
                                    onCheckedChange = { viewModel.setKeyboardRows(rows) },
                                    colors = toggleColors,
                                    shapes =
                                        when (index) {
                                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            KEYBOARD_ROWS_OPTIONS.lastIndex ->
                                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                        },
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            // Same 48dp min width as the grid-columns
                                            // group: the pill fills its touch slot so
                                            // the 2dp seam reads as one connected
                                            // group (content-width pills leave a wide
                                            // visual gap inside the slot).
                                            .widthIn(min = GridColumnButtonMinWidth)
                                            .semantics {
                                                testTag = "keyboard-rows-toggle"
                                                role = Role.RadioButton
                                            },
                                ) {
                                    Text(rows.toString())
                                }
                            }
                        }
                    }
                }

                // Library section: the Share mode picker row, then the paired backup
                // card below (owner feedback 2026-12-29: export + import are one paired
                // action, so they share a card). One tap target per row/card segment
                // (spec tmp/settings-row-spec.md); the Share row's positioned bounds
                // feed the mode dialog's morph origin.
                SectionHeader(stringResource(R.string.settings_section_library))
                SettingsRow(
                    modifier =
                        Modifier
                            .onGloballyPositioned { shareRowBounds = it.boundsInRoot() }
                            .semantics { testTag = "share-row" },
                    onClick = { shareDialogOpen = true },
                    corner = SettingsCardCorner.First,
                ) {
                    RowText(
                        headline = stringResource(R.string.share_title),
                        supporting = stringResource(R.string.share_supporting),
                    )
                    RowTrailingValue(
                        value = stringResource(settings.shareInMode.labelRes()),
                        testTag = "share-indicator",
                    )
                }
                // Backup pair (SAF CreateDocument / OpenDocument): launchers/dialogs live
                // in [LibraryBackup], the card stays declarative. Last corner closes the
                // Share + backup connected group.
                BackupPairCard(
                    corner = SettingsCardCorner.Last,
                    onExportClick = backup.onExportClick,
                    onImportClick = backup.onImportClick,
                )

                if (BuildConfig.DEBUG) {
                    SectionHeader(stringResource(R.string.developer_title))
                    // Two-row connected group: First + Last square the gap-facing corners
                    // so the pair reads as one rounded rectangle split by the 2dp seam.
                    // Switch row: ON seeds the demo images + tags (idempotent seeder),
                    // OFF removes exactly them; the persisted flag drives the action so a
                    // crash between write and seed self-heals on the next launch.
                    SettingsRow(corner = SettingsCardCorner.First) {
                        RowText(
                            headline = stringResource(R.string.seed_demo),
                            supporting = stringResource(R.string.seed_demo_supporting),
                        )
                        Switch(
                            checked = settings.seededImages,
                            onCheckedChange = { enabled ->
                                viewModel.setSeedDemo(enabled)
                                seedScope.launch {
                                    val repository = koin.get<LibraryRepository>()
                                    val count =
                                        if (enabled) {
                                            DebugSeeder.seed(activity, repository)
                                        } else {
                                            DebugSeeder.remove(activity, repository)
                                        }
                                    snackbarHostState.showSnackbar(
                                        activity.getString(
                                            if (enabled) R.string.seed_demo_result else R.string.seed_demo_removed,
                                            count,
                                        ),
                                    )
                                }
                            },
                            modifier =
                                Modifier.semantics {
                                    testTag = "seed-demo-switch"
                                },
                        )
                    }
                    SettingsRow(
                        modifier = Modifier.semantics { testTag = "keyboard-test-entry" },
                        corner = SettingsCardCorner.Last,
                        onClick = onOpenKeyboardTest,
                    ) {
                        RowText(
                            headline = stringResource(R.string.keyboard_test_title),
                            supporting = stringResource(R.string.keyboard_test_entry_supporting),
                        )
                        RowTrailingValue()
                    }
                }

                // Centered page footer (user decision 2026-12-28, replaces the old About
                // card): GitHub link over version, centered on the canvas. The link's 48dp
                // a11y touch box (minimumInteractiveComponentSize on the clickable Box)
                // BOTTOM-aligns its text, so the box slack sits above the link instead of
                // widening the gap to the version line (2026-12-28 feedback: tighter).
                // Bottom clearance comes from the column's PreviewStripClearance padding.
                val githubUrl = stringResource(R.string.about_github_url)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { testTag = "about-github" }
                                .clickable {
                                    val intent =
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(githubUrl),
                                        )
                                    val sink = debugHook { SettingsScreenHooks.intentSink }
                                    if (sink != null) sink(intent) else activity.startActivity(intent)
                                },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Text(
                            text = stringResource(R.string.about_github),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                    Text(
                        text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { testTag = "about-version" },
                    )
                }
            }
            PreviewSheet(
                source = viewModel.previewSource,
                // Same chip-name contract as Library's drawer (unified tags, empty smart
                // tags excluded — the ViewModel applies the same observeAllTagsUnified rule).
                tags = previewTags,
                gridColumns = settings.gridColumns,
                // Keyboard-size seam: the drawer height derives from the same geometry the
                // IME uses, at the user's step — moving the slider resizes the open preview.
                keyboardHeightStep = settings.keyboardHeightStep,
                rows = settings.keyboardRows,
                darkTheme = settings.theme.darkOrNull(isSystemInDarkTheme()),
                wallpaperColors = settings.wallpaperColors,
                expanded = previewExpanded,
                onExpandedChange = { expanded -> if (expanded) expandPreview() else collapsePreview() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (shareDialogHosted) {
        ShareModeDialog(
            open = shareDialogOpen,
            anchorBounds = shareRowBounds,
            selectedMode = settings.shareInMode,
            onSelect = { mode ->
                viewModel.setShareInMode(mode)
                shareDialogOpen = false
            },
            onDismiss = { shareDialogOpen = false },
            onExitComplete = { shareDialogHosted = false },
        )
    }

    backup.dialogs()
}

/**
 * Section label on the canvas, outside the cards: small heading between groups, matching
 * the system Settings group-header rhythm (top padding keeps group spacing). Variant C §2:
 * labels carry the accent color on the page.
 */
@Composable
private fun SectionHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        // Horizontal padding comes from the screen column (16dp) — headers align with
        // the card edges; only the group rhythm (top/bottom) lives here.
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
}

/**
 * One row as its own rounded card (per-row card pattern, tmp/settings-row-spec.md):
 * Surface(surfaceBright) on the surfaceContainer canvas (variant C §2), ≥72dp, whole-row tap target when
 * [onClick], headline/supporting/trailing. [corner] squares the corners facing the group
 * gap ([settingsCardShape]) so connected cards read as one rounded rectangle;
 * separator-free within the card — separation between cards is shape/edge plus the ~2dp
 * canvas gap from the parent Column.
 */
@Composable
private fun SettingsRow(
    modifier: Modifier = Modifier,
    corner: SettingsCardCorner = SettingsCardCorner.Single,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        // Variant C §2: row cards lift to surfaceBright off the page canvas.
        color = MaterialTheme.colorScheme.surfaceBright,
        shape = settingsCardShape(corner),
    ) {
        SettingsRowContent(onClick = onClick, content = content)
    }
}

/**
 * Corner treatment for a row card within its connected group: cards separated by the
 * ~2dp canvas gap read as one rounded rectangle split by hairlines, so only the group's
 * outer corners stay rounded. [Single] is the fully-rounded card for a section whose
 * rows stand alone (one row per section, or a deliberately separate card).
 */
private enum class SettingsCardCorner {
    /** Standalone card: all four corners rounded. */
    Single,

    /** First card of a connected group: top corners rounded, bottom square. */
    First,

    /** Middle card of a connected group: all corners square. */
    Middle,

    /** Last card of a connected group: bottom corners rounded, top square. */
    Last,
}

/**
 * Card shape for a [SettingsCardCorner]: reuses the medium radius the per-row cards use
 * ([MaterialTheme.shapes.medium]) and squares the corners facing the group gap, so a
 * connected group reads as one rounded rectangle split by the ~2dp canvas gap.
 */
@Composable
private fun settingsCardShape(corner: SettingsCardCorner): Shape {
    val medium = MaterialTheme.shapes.medium
    val radius = medium.topStart
    return when (corner) {
        SettingsCardCorner.Single -> medium
        SettingsCardCorner.First ->
            RoundedCornerShape(
                topStart = radius,
                topEnd = radius,
                bottomEnd = ZeroCornerSize,
                bottomStart = ZeroCornerSize,
            )
        SettingsCardCorner.Middle ->
            RoundedCornerShape(
                topStart = ZeroCornerSize,
                topEnd = ZeroCornerSize,
                bottomEnd = ZeroCornerSize,
                bottomStart = ZeroCornerSize,
            )
        SettingsCardCorner.Last ->
            RoundedCornerShape(
                topStart = ZeroCornerSize,
                topEnd = ZeroCornerSize,
                bottomEnd = radius,
                bottomStart = radius,
            )
    }
}

/**
 * Row anatomy without the card Surface: ≥72dp, 16dp padding, whole-row tap target when
 * [onClick]. Shared by [SettingsRow] (one row per card).
 */
@Composable
private fun SettingsRowContent(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** Seam between the paired backup cells: the app's 2dp card-seam width, in the page
 *  canvas color, so the card reads as one rounded rectangle split into two halves. */
private val BackupCellSeamWidth = 2.dp

/**
 * Paired backup card: one card holding two equal-width tap cells (export / import) under
 * the group headline. The cells are ONE logical action group (owner feedback
 * 2026-12-29), split by the app's 2dp canvas-colored seam instead of stacked rows; the
 * card itself keeps the per-row card pattern (surfaceBright, ≥72dp).
 */
@Composable
private fun BackupPairCard(
    corner: SettingsCardCorner,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    SettingsRow(corner = corner) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    stringResource(R.string.settings_backup_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    stringResource(R.string.settings_backup_supporting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Seam row: the canvas-colored gap spans the full cell height (IntrinsicSize),
            // matching the 2dp gaps that separate stacked cards.
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                BackupActionCell(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.FileUpload,
                    label = stringResource(R.string.settings_export_title),
                    testTag = "export-library-row",
                    onClick = onExportClick,
                )
                Box(
                    Modifier
                        .width(BackupCellSeamWidth)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                )
                BackupActionCell(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.FileDownload,
                    label = stringResource(R.string.settings_import_title),
                    testTag = "import-backup-row",
                    onClick = onImportClick,
                )
            }
        }
    }
}

/** One tappable cell of [BackupPairCard]: icon over label, ≥48dp via the M3 floor. */
@Composable
private fun BackupActionCell(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onClick)
                .semantics { this.testTag = testTag }
                .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        // 4dp = icon-to-label gap inside the cell.
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RowScope.RowText(
    headline: String,
    supporting: String? = null,
) {
    Column(modifier = Modifier.weight(1f)) {
        Text(headline, style = MaterialTheme.typography.bodyLarge)
        if (supporting != null) {
            Text(
                supporting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Trailing slot for tappable rows (spec: value-picker/nav anatomy): muted meta value and an
 * optional decorative chevron, vertically centered by the row. M3 ListItem allows trailing
 * meta text/icon; both captured real examples (system Settings, Google Photos) keep the
 * value muted like supporting text.
 */
@Composable
private fun RowScope.RowTrailingValue(
    value: String? = null,
    testTag: String? = null,
    showChevron: Boolean = true,
    valueStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    if (value != null) {
        Text(
            value,
            style = valueStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                if (testTag != null) {
                    Modifier.semantics { this.testTag = testTag }
                } else {
                    Modifier
                },
        )
    }
    if (showChevron) {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }
