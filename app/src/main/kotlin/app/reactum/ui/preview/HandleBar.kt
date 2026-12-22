package app.reactum.ui.preview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.reactum.R

/**
 * Slim persistent bottom strip (~28dp): grab handle + keyboard icon + "Preview keyboard".
 * Tap expands the preview panel (spec §9). Host sits above the navigation bar area.
 */
@Composable
fun HandleBar(
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Outer node carries "handle-bar"; the clickable Row carries "handle-bar-expand".
    // (A clickable node merges descendant semantics — tags must live on distinct nodes.)
    Box(modifier = modifier.semantics { testTag = "handle-bar" }) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Guide §8: 48dp hit target on the 28dp visual strip.
                    .minimumInteractiveComponentSize()
                    .height(28.dp)
                    .clickable(onClick = onExpand)
                    .semantics { testTag = "handle-bar-expand" },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
            Text(text = stringResource(R.string.preview_keyboard))
        }
    }
}
