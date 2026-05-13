package app.pjb.reactum.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.appPrefs
import app.pjb.reactum.lib.data.prefs.ThemeMode
import app.pjb.reactum.reactumApp
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
) {
    val context = LocalContext.current
    val reactumApp = context.reactumApp
    val prefs = reactumApp.appPrefs
    val scope = rememberCoroutineScope()

    val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = app.pjb.reactum.lib.data.prefs.ThemeMode.System)

    Column(
        modifier = modifier
            .padding(paddingValues)
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            ListItem(
                headlineContent = { Text("Enable keyboard") },
                supportingContent = { Text("Open keyboard settings") },
                modifier = Modifier.clickable {
                    context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                },
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleMedium,
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = {
                                scope.launch {
                                    prefs.setThemeMode(mode)
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(mode.name, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Default tag filter",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "None",
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
