package app.reactum.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.BuildConfig
import app.reactum.R
import app.reactum.data.prefs.ShareInMode
import app.reactum.data.prefs.ThemeMode
import org.koin.android.ext.android.getKoin

/** Test hook: captures launched intents instead of starting activities. */
object SettingsScreenHooks {
    var intentSink: ((Intent) -> Unit)? = null
}

/** Settings screen (spec §9): theme, share-in mode, keyboard shortcut, about/version. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SettingsScreen(onBack: () -> Unit) {
    val activity = checkNotNull(androidx.activity.compose.LocalActivity.current)
    val koin = activity.getKoin()
    val seedScope = androidx.compose.runtime.rememberCoroutineScope()
    val viewModel: SettingsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(koin.get()) as T
        },
    )
    val settings by viewModel.settings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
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
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .semantics { testTag = "settings-screen" }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.theme_title))
            // Material You control group for mutually-exclusive choices (critique pass).
            SingleChoiceSegmentedButtonRow {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = settings.theme == mode,
                        onClick = { viewModel.setTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ThemeMode.entries.size,
                            baseShape = SegmentedButtonDefaults.baseShape,
                        ),
                        label = { Text(stringResource(mode.labelRes())) },
                        modifier = Modifier.semantics { testTag = "theme-${mode.name.lowercase()}" },
                    )
                }
            }

            Text(stringResource(R.string.share_title))
            ShareInMode.entries.forEach { mode ->
                Row {
                    RadioButton(
                        selected = settings.shareInMode == mode,
                        onClick = { viewModel.setShareInMode(mode) },
                        modifier = Modifier.semantics { testTag = "share-${mode.name.lowercase()}" },
                    )
                    Text(stringResource(mode.labelRes()))
                }
            }

            androidx.compose.material3.Button(
                onClick = {
                    val intent = Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)
                    val sink = SettingsScreenHooks.intentSink
                    if (sink != null) sink(intent) else activity.startActivity(intent)
                },
                modifier = Modifier.semantics { testTag = "enable-keyboard" },
            ) {
                Text(stringResource(R.string.enable_keyboard))
            }

            if (BuildConfig.DEBUG) {
                androidx.compose.material3.Button(
                    onClick = {
                        seedScope.launch {
                            val count = app.reactum.data.seed.DebugSeeder.seed(
                                activity, koin.get<app.reactum.data.LibraryRepository>()
                            )
                            android.widget.Toast.makeText(
                                activity,
                                activity.getString(R.string.seed_demo_result, count),
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    modifier = Modifier.semantics { testTag = "seed-demo" },
                ) {
                    Text(stringResource(R.string.seed_demo))
                }
            }

            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                modifier = Modifier.semantics { testTag = "about-version" },
            )
        }
    }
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