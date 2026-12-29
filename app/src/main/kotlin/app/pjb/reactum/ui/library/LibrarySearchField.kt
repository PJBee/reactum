package app.pjb.reactum.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import kotlinx.coroutines.delay

/**
 * Library search — variant C §4.6: a filled `surfaceBright` pill (CircleShape) with a
 * placeholder + leading search icon instead of a floating label. Rest shows no outline or
 * underline; focus adds a 2dp `primary` ring around the pill (the only focus signal besides
 * the caret). The component's own container and indicator stay transparent so the
 * parent-drawn fill + ring are the only visible surface treatment. The `search-field` test
 * tag, `clear_search` description, 300ms debounce, and single-line behavior are unchanged.
 */
@Composable
internal fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusedChange: (Boolean) -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(text) {
        delay(SEARCH_DEBOUNCE_MS)
        onQueryChange(text)
    }
    val searchHint = stringResource(R.string.search_hint)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    // Settled spec decision 8: focus drives the IME-helper strip above the field.
    LaunchedEffect(focused) { onFocusedChange(focused) }
    TextField(
        value = text,
        onValueChange = { text = it },
        modifier =
            Modifier
                .fillMaxWidth()
                // Tightened app-bar → search rhythm (user report: too much padding above
                // the search bar): 24dp → 8dp, matching the grid's 8dp content padding.
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                // Fill first, then the focus ring: draw order puts the ring over the fill
                // (the transparent TextField container draws over both), so the 2dp border
                // stays visible at the pill edge. Transparent when unfocused = no outline
                // at rest (§4.6).
                .background(MaterialTheme.colorScheme.surfaceBright, CircleShape)
                .border(
                    width = 2.dp,
                    color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = CircleShape,
                ).semantics {
                    testTag = "search-field"
                    // Persistent accessible name for TalkBack once the field is filled
                    // (the placeholder alone is not announced as the field name, §6).
                    contentDescription = searchHint
                },
        shape = CircleShape,
        placeholder = { Text(searchHint) },
        leadingIcon = {
            Icon(
                Icons.Filled.Search,
                contentDescription = stringResource(R.string.search_hint),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { text = "" }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        interactionSource = interactionSource,
        singleLine = true,
        colors = searchFieldColors(),
    )
}

/** Variant C §4.6 search-pill palette: the component's container and indicator stay
 * transparent (the parent modifier chain draws the surfaceBright fill and the 2dp focus
 * ring), entered text is onSurface, placeholder/icons onSurfaceVariant. */
@Composable
private fun searchFieldColors(): TextFieldColors =
    TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        // No underline at rest or on focus (§4.6): the focus ring replaces it.
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )
