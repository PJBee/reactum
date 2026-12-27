package app.pjb.reactum.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R

/**
 * Inline first-run prompt (replaces the deleted onboarding screen): a full-bleed accent band
 * (primaryContainer, variant C §2) edge-to-edge on the library canvas, shown while the
 * Reactum IME is not enabled and gone once it is (guide §7 persistent state). Enabling an
 * IME is a privileged system action, so the CTA opens input-method settings instead of
 * faking a toggle. Copy + CTA are centered (2026-12-27 user decision): the one-line copy
 * centers cleanly, and the first-run prompt is the library's hero moment — same centered
 * text+CTA language as the keyboard panel's empty state; left alignment is the M3 Banner
 * component's default, not this custom band's.
 */
@Composable
internal fun EnableKeyboardBanner(
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        // Variant C §2: accent band — primaryContainer fill, onPrimaryContainer copy; the
        // CTA Button below keeps M3's default primary fill.
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        // Zero radius: a full-bleed band with rounded corners would notch the page
        // background at both screen edges and read as an artifact, not a design.
        shape = RoundedCornerShape(0.dp),
        modifier = modifier.fillMaxWidth().semantics { testTag = "enable-keyboard-banner" },
    ) {
        Column(
            // 16.dp inset keeps copy/CTA off the screen edge and aligned with the
            // screen's 16.dp gutter (search field, tag row) — same value as the
            // former outer horizontal margin.
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.onboarding_supporting),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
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
