package app.reactum.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.reactum.BuildConfig
import app.reactum.R
import app.reactum.data.LibraryRepository
import app.reactum.data.prefs.ShareInMode
import app.reactum.data.prefs.ThemeMode
import app.reactum.data.seed.DebugSeeder
import app.reactum.ui.onboarding.isReactumImeEnabled
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin

/**
 * Test hooks: [intentSink] captures launched intents instead of starting activities;
 * [imeEnabledOverride] forces the IME-enabled state so tests are deterministic
 * (the device's real IME list is environment-dependent).
 */
object SettingsScreenHooks {
    var intentSink: ((Intent) -> Unit)? = null
    var imeEnabledOverride: Boolean? = null
}

/**
 * Settings screen (spec §9), modeled on the Google Photos app settings
 * (evidence: tmp/photos_*.png, 2026-12-21): a tinted screen background carrying a
 * single rounded container that wraps the whole settings list (72dp-tall one-line
 * rows separated by thin full-width dividers, 16dp side margins) — only the outer
 * bounds are rounded, per the Photos pattern; a large left-aligned display title
 * under the back arrow (Preferences-screen anatomy: headline + supporting, trailing
 * control, no leading icons), and a plain footer text block for version + link —
 * no card chrome around the about info.
 */
@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun SettingsScreen(onBack: () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val koin = activity.getKoin()
    val seedScope = rememberCoroutineScope()
    val viewModel: SettingsViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(koin.get()) {
                    SettingsScreenHooks.imeEnabledOverride ?: activity.isReactumImeEnabled()
                } as T
        },
    )
    val settings by viewModel.settings.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardEnabled = viewModel.keyboardEnabled()
    var shareDialogOpen by remember { mutableStateOf(false) }

    Scaffold(
        // Photos paints the settings canvas in a container tone so the grouped list
        // container reads as a distinct surface; semantic role only (docs/ui-design.md).
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.action_settings)) },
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
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .semantics { testTag = "settings-screen" }
                .padding(horizontal = 16.dp),
        ) {
            // Grouped list: ONE rounded container wraps the whole settings list —
            // only the outer bounds are rounded; rows are square-edged and
            // separated by thin full-width dividers, no gutters (Photos pattern,
            // user observation 2026-12-21). Row height 72dp (216px at 480dpi).
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    SettingsRow {
                        RowText(
                            headline = stringResource(R.string.theme_title),
                        )
                        // Connected button group per docs/ui-design.md (stable API since
                        // material3 1.5.0); three fixed options, so no overflow indicator.
                        // Photos dictates the list chrome, not the selection control: the
                        // group's silhouette keeps the three-way choice self-contained
                        // inside the trailing slot at phone width.
                        ConnectedGroupScope {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            ) {
                                ThemeMode.entries.forEachIndexed { index, mode ->
                                    ToggleButton(
                                        checked = settings.theme == mode,
                                        onCheckedChange = { viewModel.setTheme(mode) },
                                        shapes = when (index) {
                                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            ThemeMode.entries.lastIndex ->
                                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                        },
                                        modifier = Modifier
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

                    HorizontalDivider()

                    // Value-row pattern kept from the current design (user decision
                    // 2026-12-21): trailing indicator of the current selection, row tap
                    // opens the single-choice dialog; the row height never moves when
                    // the selection changes.
                    SettingsRow(
                        onClick = { shareDialogOpen = true },
                        modifier = Modifier.semantics { testTag = "share-row" },
                    ) {
                        RowText(
                            headline = stringResource(R.string.share_title),
                            supporting = stringResource(R.string.share_supporting),
                        )
                        Text(
                            stringResource(settings.shareInMode.labelRes()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { testTag = "share-indicator" },
                        )
                    }

                    HorizontalDivider()

                    SettingsRow {
                        RowText(
                            headline = stringResource(R.string.keyboard_title),
                            supporting = stringResource(
                                if (keyboardEnabled) R.string.onboarding_enabled
                                else R.string.onboarding_disabled,
                            ),
                        )
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                                val sink = SettingsScreenHooks.intentSink
                                if (sink != null) sink(intent) else activity.startActivity(intent)
                            },
                            enabled = !keyboardEnabled,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics { testTag = "enable-keyboard" },
                        ) {
                            Text(stringResource(R.string.enable_keyboard))
                        }
                    }

                    if (BuildConfig.DEBUG) {
                        HorizontalDivider()
                        SettingsRow {
                            RowText(headline = stringResource(R.string.developer_title))
                            TextButton(
                                onClick = {
                                    seedScope.launch {
                                        val count = DebugSeeder.seed(
                                            activity, koin.get<LibraryRepository>()
                                        )
                                        snackbarHostState.showSnackbar(
                                            activity.getString(R.string.seed_demo_result, count),
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { testTag = "seed-demo" },
                            ) {
                                Text(stringResource(R.string.seed_demo))
                            }
                        }
                    }
                }
            }

            if (shareDialogOpen) {
                // M3 single-choice dialog: radio rows, select-to-apply-and-close.
                AlertDialog(
                    onDismissRequest = { shareDialogOpen = false },
                    // Select-to-apply-and-close: no confirm button needed.
                    confirmButton = {},
                    title = { Text(stringResource(R.string.share_title)) },
                    text = {
                        Column {
                            ShareInMode.entries.forEach { mode ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .semantics(mergeDescendants = true) {
                                            testTag = "share-${mode.name.lowercase()}"
                                            role = Role.RadioButton
                                        }
                                        .clickable {
                                            viewModel.setShareInMode(mode)
                                            shareDialogOpen = false
                                        },
                                ) {
                                    RadioButton(
                                        selected = settings.shareInMode == mode,
                                        onClick = null,
                                    )
                                    Text(stringResource(mode.labelRes()))
                                }
                            }
                        }
                    },
                )
            }

            // Photos footer anatomy (tmp/photos_02_main_settings.png): plain text
            // lines at the screen margin — "2026 github.com/PJBee/reactum" with
            // the repo as an underlined link, then the version line. No card.
            Column(
                modifier = Modifier.padding(top = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.about_year),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val githubUrl = stringResource(R.string.about_github_url)
                    Text(
                        stringResource(R.string.about_github),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .semantics { testTag = "about-github" }
                            .minimumInteractiveComponentSize()
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(githubUrl))
                                val sink = SettingsScreenHooks.intentSink
                                if (sink != null) sink(intent) else activity.startActivity(intent)
                            },
                    )
                }
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { testTag = "about-version" },
                )
            }
        }
    }
}

/**
 * One settings row inside the grouped list container: square edges (the container's
 * rounded outer bounds and the inter-row dividers carry the separation), 72dp
 * minimum row height (Photos: 216px at 480dpi), 16dp inner margins. [onClick] makes
 * the whole row the tap target (48dp floor guaranteed by the height).
 */
@Composable
private fun SettingsRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** Headline + optional supporting text filling the leading side of a list row. */
@Composable
private fun RowScope.RowText(headline: String, supporting: String? = null) {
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
 * Runs a connected button group under standard motion. The expressive fastSpatial
 * spring (damping 0.6, stiffness 800) overshoots the selection shape morph, so a
 * picked button flashes its squared resting silhouette before settling into the
 * pill; standard (damping 0.9, stiffness 1400) settles it crisply, as the
 * reference connected-group implementations do. docs/ui-design.md allows
 * standard() for minimal bounce.
 */
@Composable
private fun ConnectedGroupScope(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        motionScheme = MotionScheme.standard(),
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
        content = content,
    )
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun ShareInMode.labelRes(): Int = when (this) {
    ShareInMode.QUICK -> R.string.share_quick
    ShareInMode.REVIEW -> R.string.share_review
}