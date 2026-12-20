package app.reactum.ui.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R
import app.reactum.core.SourceQuery
import app.reactum.data.source.LocalLibrarySource
import app.reactum.pickerui.PickerPanel

/** Keyboard-height preview surface (spec §9): real [PickerPanel] over [LocalLibrarySource]. */
private const val PANEL_HEIGHT_DP = 300

@Composable
fun PreviewPanel(
    source: LocalLibrarySource,
    tags: List<String>,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val images by produceState(initialValue = emptyList(), source) {
        value = source.query(SourceQuery())
    }
    var loaded by androidx.compose.runtime.remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(PANEL_HEIGHT_DP.dp)
            .semantics { testTag = "preview-panel" },
        tonalElevation = 3.dp,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.preview_keyboard),
                    modifier = Modifier.padding(start = 16.dp),
                )
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.semantics { testTag = "preview-collapse" },
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.preview_collapse))
                }
            }
            androidx.compose.runtime.LaunchedEffect(images) { loaded = true }
            PickerPanel(
                images = images,
                loading = !loaded,
                tags = tags,
                activeTag = null,
                enabled = false, // preview: taps are no-ops (disabledMessage shown instead)
                disabledMessage = stringResource(R.string.preview_disabled),
                onTagSelected = {},
                onImageTap = {},
                cellModel = { LocalLibrarySource.fileUri(it.refId.toLong()) },
            )
        }
    }
}