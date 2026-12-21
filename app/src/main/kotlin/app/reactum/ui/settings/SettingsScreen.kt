package app.reactum.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .semantics { testTag = "settings-screen" }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            SettingsSection(title = stringResource(R.string.theme_title), card = false) {
                // Connected button group per docs/ui-design.md (stable API since
                // material3 1.5.0); three fixed options, so no overflow indicator.
                // On the screen background, like the reference implementations: a
                // tonal card behind the group collides with the unselected container
                // role (surfaceContainer) and hides the resting silhouette.
                ConnectedGroupScope {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        modifier = Modifier.fillMaxWidth(),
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
                                    .weight(1f)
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

            SettingsSection(title = stringResource(R.string.share_title), card = false) {
                // Connected button group per docs/ui-design.md, same pattern as
                // the theme selector; two fixed options, so no overflow indicator.
                ConnectedGroupScope {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ShareInMode.entries.forEachIndexed { index, mode ->
                            ToggleButton(
                                checked = settings.shareInMode == mode,
                                onCheckedChange = { viewModel.setShareInMode(mode) },
                                shapes = if (index == 0) {
                                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                                } else {
                                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .semantics {
                                        testTag = "share-${mode.name.lowercase()}"
                                        role = Role.RadioButton
                                    },
                            ) {
                                Text(stringResource(mode.labelRes()))
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(settings.shareInMode.helperRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsSection(title = stringResource(R.string.keyboard_title)) {
                Button(
                    onClick = {
                        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                        val sink = SettingsScreenHooks.intentSink
                        if (sink != null) sink(intent) else activity.startActivity(intent)
                    },
                    enabled = !keyboardEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .semantics { testTag = "enable-keyboard" },
                ) {
                    Text(stringResource(R.string.enable_keyboard))
                }
                Text(
                    text = stringResource(
                        if (keyboardEnabled) R.string.onboarding_enabled
                        else R.string.onboarding_disabled,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (BuildConfig.DEBUG) {
                SettingsSection(title = stringResource(R.string.developer_title)) {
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
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .semantics { testTag = "seed-demo" },
                    ) {
                        Text(stringResource(R.string.seed_demo))
                    }
                }
            }

            SettingsSection(title = stringResource(R.string.about_title)) {
                val githubUrl = stringResource(R.string.about_github_url)
                Text(
                    text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { testTag = "about-version" },
                )
                Text(
                    text = stringResource(R.string.about_github),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .semantics { testTag = "about-github" }
                        .clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(githubUrl))
                            val sink = SettingsScreenHooks.intentSink
                            if (sink != null) sink(intent) else activity.startActivity(intent)
                        },
                )
            }
        }
    }
}

/** Titled section: header + tonal card, per the settings-critique grouping (F1). */
@Composable
private fun SettingsSection(
    title: String,
    card: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (card) {
            Surface(
                tonalElevation = 2.dp,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
            }
        } else {
            content()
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

private fun ShareInMode.helperRes(): Int = when (this) {
    ShareInMode.QUICK -> R.string.share_quick_helper
    ShareInMode.REVIEW -> R.string.share_review_helper
}