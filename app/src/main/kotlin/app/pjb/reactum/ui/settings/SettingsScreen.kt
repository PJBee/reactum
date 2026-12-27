package app.pjb.reactum.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pjb.reactum.BuildConfig
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.prefs.GRID_COLUMN_OPTIONS
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.data.seed.DebugSeeder
import app.pjb.reactum.ui.preview.PreviewDismissLayer
import app.pjb.reactum.ui.preview.PreviewSheet
import app.pjb.reactum.ui.theme.darkOrNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin
import java.text.NumberFormat
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp as lerpColor

// 48dp = M3 minimum interactive size. One-digit buttons paint only ~40dp wide, so
// without this floor the touch-target reserve shows up as extra gap between buttons.
private val GridColumnButtonMinWidth = 48.dp

/** Gap between the keyboard-size slider and its Short/Tall endpoint labels. */
private val KeyboardSizeLabelGap = 8.dp

/** Slider-row share of the keyboard-size row: the text column keeps 1.0, the slider gets 1.4. */
private const val KEYBOARD_SIZE_SLIDER_WEIGHT = 1.4f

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
    val settings by viewModel.settings.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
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
    val previewTags by viewModel.previewTags.collectAsState()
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
                        // the strip overlays only this band, so the About card can always
                        // be scrolled fully clear of it.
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
                // Appearance = connected two-row group (Theme + Wallpaper colors): First
                // squares the bottom corners so the pair reads as one rounded rectangle.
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
                SettingsRow(corner = SettingsCardCorner.Last) {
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
                SectionHeader(stringResource(R.string.settings_section_library))
                // Two-row connected group (Grid columns + Import below): First squares the
                // bottom corners so the pair reads as one rounded rectangle split by the
                // 2dp seam.
                SettingsRow(corner = SettingsCardCorner.First) {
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

                // Last card of the Library group: the row's own title ("Import from other
                // apps", same string as the dialog title — consistent labeling) labels the
                // row; the section header above owns the group. The former 8dp top spacing
                // (lone-card treatment) is gone — the joined group's 2dp seam owns it now.
                // One tap target per row (spec tmp/settings-row-spec.md): the whole row
                // opens the import-mode dialog; value + chevron sit inside its centered
                // box. The positioned bounds feed the dialog's morph origin.
                SettingsRow(
                    modifier =
                        Modifier
                            .onGloballyPositioned { shareRowBounds = it.boundsInRoot() }
                            .semantics { testTag = "share-row" },
                    corner = SettingsCardCorner.Last,
                    onClick = { shareDialogOpen = true },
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

                // Keyboard-size section (2026-12-27 decision, reversed by user: sits ABOVE
                // the Developer block): stepped slider over the four settled size steps
                // (0 = Short … 3 = Tall, default 2). Material3 Slider with steps = 2 over
                // 0f..3f yields exactly 4 endpoint-inclusive stops (resolved 1.5.0:
                // tickFractions = steps + 2 ticks at i/(steps+1)). The step feeds the
                // provider settings query → IME derived strip geometry; the preview drawer
                // derives from the same function, so preview == IME. The old "below
                // Developer" placement only existed to keep the debug seed switch clear of
                // the bottom snackbar band; with About below it, the seed row is no longer
                // the last row, and the seed test scrolls the row into view before tapping.
                SectionHeader(stringResource(R.string.settings_section_keyboard))
                SettingsRow {
                    RowText(
                        headline = stringResource(R.string.keyboard_size_title),
                        supporting = stringResource(R.string.keyboard_size_supporting),
                    )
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

                SectionHeader(stringResource(R.string.about_title))
                // One compact card for the whole section (user-approved relayout): app name
                // top-left with the GitHub link trailing on the same row, version identifier
                // underneath left-aligned. Separation inside the card is spacing only —
                // hairlines were rejected. The GitHub entry is an underlined link (tap
                // target = the link), not a whole-row tap.
                val githubUrl = stringResource(R.string.about_github_url)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    // Variant C §2: card lifts to surfaceBright off the page canvas.
                    color = MaterialTheme.colorScheme.surfaceBright,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        // Asymmetric top padding ON PURPOSE — the card's top/bottom inner
                        // gaps are measured ink-to-edge, not padding-to-edge. The GitHub
                        // link's minimumInteractiveComponentSize() inflates the row above to
                        // 48dp with its text centered inside, so CenterVertically leaves
                        // (48−24)/2 = 12dp of slack above the bodyLarge line box, plus ~6dp
                        // of line-box inset above the "Reactum" ink (Compose puts extra
                        // line-height below the baseline). Measured on emulator-5554
                        // (480dpi, font scale 1.0): top gap = top padding + 54px, bottom gap
                        // = bottom padding + 5px (the bodySmall version ink sits ~1.7dp above
                        // its line-box bottom). Zero top padding equalizes the ink gaps at
                        // 54px vs 53px (Δ1px, within the 2px tolerance) at the default font
                        // scale; the 48dp link touch target is kept (a11y floor).
                        modifier =
                            Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 0.dp,
                                bottom = 16.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(R.string.about_github),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = TextDecoration.Underline,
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
                                            val sink = SettingsScreenHooks.intentSink
                                            if (sink != null) sink(intent) else activity.startActivity(intent)
                                        },
                            )
                        }
                        Text(
                            text =
                                stringResource(
                                    R.string.about_version,
                                    BuildConfig.VERSION_NAME,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { testTag = "about-version" },
                        )
                    }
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
}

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
private fun ShareModeDialog(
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
 * [onClick]. Shared by [SettingsRow] (one row per card) and grouped cards that stack
 * several rows in one Surface (About section).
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

private fun ShareInMode.labelRes(): Int =
    when (this) {
        ShareInMode.QUICK -> R.string.share_quick
        ShareInMode.REVIEW -> R.string.share_review
    }

private fun ShareInMode.descriptionRes(): Int =
    when (this) {
        ShareInMode.QUICK -> R.string.share_quick_supporting
        ShareInMode.REVIEW -> R.string.share_review_supporting
    }
