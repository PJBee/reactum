package app.pjb.reactum.ui.library

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.ImeAction
import app.pjb.reactum.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * The Library top bar rendered with material3 1.5.0 `AppBarWithSearch`
 * (`@ExperimentalMaterial3Api`): the search field lives IN the bar next to the actions
 * (the component has no title slot, so the screen title is dropped), replacing the old
 * `TopAppBar` + in-column search pill.
 *
 * Preserved from the former [SearchField] contract: the `search-field` testTag, the
 * `search_hint` accessible name, the 300ms debounce ([SEARCH_DEBOUNCE_MS]), the clear
 * button (`clear_search` description), and the focus-driven IME-helper strip callback.
 * Filtering stays identical (same VM path); the IME search action commits immediately.
 *
 * Accessibility: the input field carries the persistent `search_hint` contentDescription;
 * the bar's own window insets handle the status bar (no separate inset assertion needed).
 *
 * Containment: the opt-in is localized to this file plus the single swap site in
 * [LibraryScreen]'s topBar slot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibrarySearchAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusedChange: (Boolean) -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val searchBarState = rememberSearchBarState()
    // Text state is saveable so the query survives rotation; the initial value matches the
    // committed VM query (same contract as the old rememberSaveable text state).
    val textFieldState = rememberTextFieldState(query)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    // Settled spec decision 8 parity: focus drives the IME-helper strip.
    LaunchedEffect(focused) { onFocusedChange(focused) }
    // Live filtering with the same 300ms debounce as SearchField (SEARCH_DEBOUNCE_MS):
    // snapshotFlow over the text buffer replays on every edit, collectLatest restarts the
    // delay per keystroke. The IME search action commits immediately via onSearch.
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collectLatest { text ->
                delay(SEARCH_DEBOUNCE_MS)
                onQueryChange(text)
            }
    }
    val searchHint = stringResource(R.string.search_hint)
    AppBarWithSearch(
        state = searchBarState,
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = { onQueryChange(it) },
                modifier =
                    Modifier.semantics {
                        testTag = "search-field"
                        // Persistent accessible name for TalkBack (SearchField parity).
                        contentDescription = searchHint
                    },
                placeholder = { Text(searchHint) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = searchHint,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    // Clear button parity with SearchField: visible once text is entered.
                    val hasText = textFieldState.text.isNotEmpty()
                    if (hasText) {
                        IconButton(onClick = { textFieldState.edit { replace(0, length, "") } }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                interactionSource = interactionSource,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
        },
        actions = actions,
        // Variant C parity: the search bar container lifts to surfaceBright so the field
        // reads like the old search pill on the surfaceContainer page canvas.
        colors =
            SearchBarDefaults.appBarWithSearchColors(
                searchBarColors =
                    SearchBarDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceBright,
                    ),
            ),
    )
}
