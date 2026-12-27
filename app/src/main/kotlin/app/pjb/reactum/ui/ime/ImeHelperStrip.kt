package app.pjb.reactum.ui.ime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R

/**
 * Settled tag-manager spec (decision 8): when Reactum is the DEFAULT input method and an
 * in-app text field is focused, typing is impossible — so the screen shows this strip above
 * the field with the escape hatch. "Pick another" opens the system input-method PICKER
 * ([openImePicker] → `InputMethodManager.showInputMethodPicker()`, the API that opens the
 * chooser; ACTION_INPUT_METHOD_SETTINGS would only open the settings screen).
 *
 * Callers gate visibility on focus + default-IME state (and test hooks); this component is
 * the calm surfaceContainerLow strip itself.
 */
@Composable
fun ImeHelperStrip(
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { testTag = "ime-helper-strip" },
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.ime_helper_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onPick,
                modifier = Modifier.semantics { testTag = "ime-helper-pick" },
            ) { Text(stringResource(R.string.ime_helper_action)) }
        }
    }
}
