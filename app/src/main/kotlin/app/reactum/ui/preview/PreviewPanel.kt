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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R
import app.reactum.core.SourceQuery
import app.reactum.data.source.LocalLibrarySource
import app.reactum.ui.components.TagChipRow

private const val PANEL_HEIGHT_DP = 300

/** Keyboard-height preview surface: app-local grid over [LocalLibrarySource] (guide §7 disabled overlay). */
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
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(images) { loaded = true }
    Surface(
        modifier =
            modifier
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
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 16.dp),
                )
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.semantics { testTag = "preview-collapse" },
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.preview_collapse),
                    )
                }
            }
            TagChipRow(tags = tags, activeTag = null, onTagSelected = {})
            PreviewGrid(
                images = images,
                loading = !loaded,
                enabled = false, // preview: taps are no-ops (disabledMessage shown instead)
                disabledMessage = stringResource(R.string.preview_disabled),
                onImageTap = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}
