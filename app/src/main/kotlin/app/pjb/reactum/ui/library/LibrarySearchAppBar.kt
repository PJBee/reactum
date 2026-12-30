package app.pjb.reactum.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarDefaults.appBarWithSearchColors
import androidx.compose.material3.SearchBarDefaults.colors
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.pjb.reactum.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibrarySearchAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val textFieldState = rememberTextFieldState(query)
    val searchBarState = rememberSearchBarState()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Live filter-as-you-type: the field only reports via onSearch, so mirror text changes.
    LaunchedEffect(textFieldState.text.toString()) { onQueryChange(textFieldState.text.toString()) }
    // System back closes the search first instead of leaving the screen.
    BackHandler { onClose() }
    // Focus leaves with the composable; make sure the IME goes with it.
    DisposableEffect(Unit) {
        onDispose { keyboardController?.hide() }
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    AppBarWithSearch(
        state = searchBarState,
        navigationIcon = { SearchBackButton(onClose) },
        inputField = { SearchInputField(textFieldState, searchBarState, focusRequester, onQueryChange) },
        colors = searchAppBarColors(),
    )
}

@Composable
private fun SearchBackButton(onClose: () -> Unit) {
    IconButton(
        onClick = onClose,
        modifier = Modifier.semantics { testTag = "search-back" },
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.action_back),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchInputField(
    textFieldState: TextFieldState,
    searchBarState: SearchBarState,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
) {
    SearchBarDefaults.InputField(
        modifier = Modifier.focusRequester(focusRequester).semantics { testTag = "search-field" },
        textFieldState = textFieldState,
        searchBarState = searchBarState,
        onSearch = { onQueryChange(it) },
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
            )
        },
        trailingIcon = {
            if (textFieldState.text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        textFieldState.edit { replace(0, textFieldState.text.length, "") }
                        onQueryChange("")
                    },
                    modifier = Modifier.semantics { testTag = "search-clear" },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_search),
                    )
                }
            }
        },
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
            ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun searchAppBarColors() =
    appBarWithSearchColors(
        searchBarColors = colors(containerColor = MaterialTheme.colorScheme.surfaceBright),
    )
