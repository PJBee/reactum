package app.pjb.reactum.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp

/** Vertical breathing room for the centered blob in the grid area: the old SkeletonGrid
 * filled the width edge-to-edge, a centered indicator needs explicit space above/below. */
private const val LOADING_VERTICAL_PADDING_DP = 32

/**
 * The Library first-load placeholder rendered with material3 1.5.0 `LoadingIndicator`
 * (`@ExperimentalMaterial3ExpressiveApi`): the morphing blob replaces the static skeleton
 * grid. The indeterminate overload is used because first-load has no progress value; the
 * component emits merged ProgressBarRangeInfo semantics (verified in the resolved 1.5.0
 * source), so TalkBack announces an indeterminate progress state.
 *
 * Containment: the opt-in is localized to this file plus the single swap site in
 * `LibraryScreen`; the `library-loading` testTag pins the loading-vs-empty distinction.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryLoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = LOADING_VERTICAL_PADDING_DP.dp)
                .semantics { testTag = "library-loading" },
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator()
    }
}
