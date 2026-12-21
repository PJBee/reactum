package app.reactum.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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

/** Settings screen (spec §9): theme, share-in mode, keyboard state, developer tools, about. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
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
        topBar = {
            CenterAlignedTopAppBar(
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
        // Row-based settings list (M3 ListItem), per the 2026-12-20 redirect: one
        // compact row per setting — headline + supporting text + trailing control —
        // on the plain screen background. The old per-section header + tonal card
        // chrome spent ~40dp of vertical space per setting for the same information;
        // rows keep every control at its 48dp target and the list tokens give the
        // headline/supporting typography and on-* colors.
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .semantics { testTag = "settings-screen" }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.theme_title)) },
                trailingContent = {
                    // Connected button group per docs/ui-design.md (stable API since
                    // material3 1.5.0); three fixed options, so no overflow indicator.
                    // Natural widths fit the trailing slot at phone width; the
                    // group's own silhouette groups it on the plain background.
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
                },
            )

            // AOSP Clock settings pattern (user decision 2026-12-21): the row is a
            // static description plus a trailing indicator of the current selection;
            // tapping it opens the single-choice dialog. The row height never moves
            // when the selection changes.
            ListItem(
                // The clickable ListItem overload in material3 1.5.0 has no headline
                // slot, so the row click rides on the non-clickable overload.
                modifier = Modifier
                    .semantics { testTag = "share-row" }
                    .clickable { shareDialogOpen = true },
                headlineContent = { Text(stringResource(R.string.share_title)) },
                supportingContent = { Text(stringResource(R.string.share_supporting)) },
                trailingContent = {
                    Text(
                        stringResource(settings.shareInMode.labelRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { testTag = "share-indicator" },
                    )
                },
            )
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

            ListItem(
                headlineContent = { Text(stringResource(R.string.keyboard_title)) },
                supportingContent = {
                    Text(
                        stringResource(
                            if (keyboardEnabled) R.string.onboarding_enabled
                            else R.string.onboarding_disabled,
                        ),
                    )
                },
                trailingContent = {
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
                },
            )

            if (BuildConfig.DEBUG) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.developer_title)) },
                    trailingContent = {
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
                    },
                )
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.about_title)) },
                supportingContent = {
                    Text(
                        stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                        modifier = Modifier.semantics { testTag = "about-version" },
                    )
                },
                trailingContent = {
                    val githubUrl = stringResource(R.string.about_github_url)
                    Text(
                        stringResource(R.string.about_github),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .semantics { testTag = "about-github" }
                            .minimumInteractiveComponentSize()
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(githubUrl))
                                val sink = SettingsScreenHooks.intentSink
                                if (sink != null) sink(intent) else activity.startActivity(intent)
                            },
                    )
                },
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

