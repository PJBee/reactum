package app.reactum.keyboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.core.ImageMeta
import app.reactum.pickerui.PickerPanel

/** Keyboard root (spec §6): chips + grid from cache, action row, empty/disabled states. */
@Composable
fun KeyboardPanel(
    images: List<ImageMeta>,
    tags: List<String>,
    activeTag: String?,
    fieldState: FieldState,
    loading: Boolean,
    onTagSelected: (String?) -> Unit,
    onImageTap: (ImageMeta) -> Unit,
    onBackspace: () -> Unit,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        when {
            fieldState == FieldState.Disabled -> {
                Text(
                    text = stringResource(R.string.disabled_message),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .semantics { testTag = "disabled-message" },
                )
            }
            !loading && images.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.empty_message))
                    IconButton(onClick = onOpenApp, modifier = Modifier.semantics { testTag = "open-app-empty" }) {
                        Icon(Icons.Filled.ExitToApp, contentDescription = stringResource(R.string.open_app))
                    }
                }
            }
            else -> {
                PickerPanel(
                    images = images,
                    tags = tags,
                    activeTag = activeTag,
                    enabled = fieldState != FieldState.Disabled,
                    disabledMessage = stringResource(R.string.disabled_message),
                    onTagSelected = onTagSelected,
                    onImageTap = { meta -> onImageTap(meta) },
                    cellModel = { meta -> LibraryClient.fileUri(meta.refId) },
                    loading = loading,
                )
            }
        }
        ActionRow(
            onBackspace = onBackspace,
            onOpenApp = onOpenApp,
            onSwitchIme = onSwitchIme,
        )
    }
}

@Composable
fun ActionRow(
    onBackspace: () -> Unit,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBackspace, modifier = Modifier.semantics { testTag = "action-backspace" }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_backspace))
        }
        IconButton(onClick = onOpenApp, modifier = Modifier.semantics { testTag = "action-open-app" }) {
            Icon(Icons.Filled.ExitToApp, contentDescription = stringResource(R.string.open_app))
        }
        IconButton(onClick = onSwitchIme, modifier = Modifier.semantics { testTag = "action-switch-ime" }) {
            Icon(Icons.Filled.Language, contentDescription = stringResource(R.string.switch_ime))
        }
    }
}