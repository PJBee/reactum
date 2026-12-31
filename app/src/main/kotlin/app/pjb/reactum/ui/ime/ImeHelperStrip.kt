package app.pjb.reactum.ui.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.unit.IntOffset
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
 * the calm surfaceContainerLow strip itself, with the show/hide motion built in (motion
 * pass wave 3, owner-approved 2026-12-31): slide/fade above the focused field on
 * `MaterialTheme.motionScheme` tokens instead of popping. Never delays task completion —
 * the strip is informational; typing/insertion paths stay untouched.
 */
@Composable
fun ImeHelperStrip(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onPick: () -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    // Slide direction: the strip emerges from the field side (starts half its height below
    // rest) and settles above the focused field — it reads as the field's helper, not a
    // banner dropping from the page top. Reduced motion auto-snaps via duration scale.
    AnimatedVisibility(
        visible = visible,
        enter =
            fadeIn(motionScheme.fastEffectsSpec()) +
                slideInVertically(motionScheme.fastSpatialSpec<IntOffset>()) { fullHeight ->
                    fullHeight / 2
                },
        exit =
            fadeOut(motionScheme.fastEffectsSpec()) +
                slideOutVertically(motionScheme.fastSpatialSpec<IntOffset>()) { fullHeight ->
                    fullHeight / 2
                },
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier =
                Modifier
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
}
