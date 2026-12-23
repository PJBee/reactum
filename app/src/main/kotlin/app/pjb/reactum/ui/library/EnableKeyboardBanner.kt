package app.pjb.reactum.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R

/**
 * Inline first-run prompt (replaces the deleted onboarding screen): a tonal banner on the
 * library canvas, shown while the Reactum IME is not enabled and gone once it is (guide §7
 * persistent state). Enabling an IME is a privileged system action, so the CTA opens
 * input-method settings instead of faking a toggle.
 */
@Composable
internal fun EnableKeyboardBanner(
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.semantics { testTag = "enable-keyboard-banner" },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_supporting),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onEnableClick,
                modifier =
                    Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { testTag = "enable-keyboard-cta" },
            ) {
                Text(stringResource(R.string.enable_keyboard))
            }
        }
    }
}
