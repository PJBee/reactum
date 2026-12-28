package app.pjb.reactum.ui.tags

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.TagCreateResult
import app.pjb.reactum.ui.ime.ImeHelperStrip
import app.pjb.reactum.ui.ime.openImePicker
import app.pjb.reactum.ui.library.LibraryScreenHooks
import app.pjb.reactum.ui.library.debugHook
import kotlinx.coroutines.launch

/**
 * FAB spawn row: materializes at the END (append at max+1 order) with the field focused;
 * inline validation errors, never a dialog. Creation routes through the repository's ONE
 * entry point ([LibraryRepository.createTag]) with inline trim/non-empty/
 * case-insensitive-duplicate errors (settled spec planning/tag-design-2026-12-27.md).
 * [focusRequester] is the parent's (list) focus requester so the spawn can request focus
 * and scroll itself into view when the IME opens.
 */
@Composable
// Extracted verbatim from TagManagerScreen (L7 sweep): same body, same suppression the
// inline spawn item carried — one cohesive animated spawn card with inline validation.
@Suppress("LongMethod")
internal fun TagSpawnCard(
    spawning: Boolean,
    onSpawnClosed: () -> Unit,
    focusRequester: FocusRequester,
    imeDefault: Boolean,
    repository: LibraryRepository,
) {
    var draft by remember { mutableStateOf("") }
    var draftError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Real focus on the spawn field (auto-focused by the parent) drives the helper strip.
    val spawnInteractionSource = remember { MutableInteractionSource() }
    val spawnFocused by spawnInteractionSource.collectIsFocusedAsState()
    AnimatedVisibility(
        visible = spawning,
        enter =
            expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit =
            shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceBright,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                // Settled spec decision 8: helper strip adjacent to the spawn
                // field itself (auto-focused on spawn), not at the top of the
                // page — the field can sit anywhere in the scrolled list.
                if (imeDefault && spawnFocused) {
                    ImeHelperStrip(
                        onPick = {
                            val sink = debugHook { LibraryScreenHooks.imePickerSink }
                            if (sink != null) sink() else context.openImePicker()
                        },
                    )
                }
                OutlinedTextField(
                    interactionSource = spawnInteractionSource,
                    value = draft,
                    onValueChange = {
                        draft = it
                        draftError = null
                    },
                    label = { Text(stringResource(R.string.tag_name_hint)) },
                    singleLine = true,
                    isError = draftError != null,
                    supportingText =
                        draftError?.let { error ->
                            { Text(error, modifier = Modifier.semantics { testTag = "tag-new-error" }) }
                        },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .semantics { testTag = "tag-new-field" },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            onSpawnClosed()
                            draft = ""
                            draftError = null
                        },
                    ) { Text(stringResource(android.R.string.cancel)) }
                    TextButton(
                        modifier = Modifier.semantics { testTag = "tag-new-confirm" },
                        onClick = {
                            scope.launch {
                                when (val result = repository.createTag(draft)) {
                                    is TagCreateResult.Created -> {
                                        onSpawnClosed()
                                        draft = ""
                                        draftError = null
                                    }
                                    TagCreateResult.Blank ->
                                        draftError =
                                            context.resources
                                                .getString(R.string.tag_error_blank)
                                    is TagCreateResult.Duplicate ->
                                        draftError =
                                            context.resources
                                                .getString(
                                                    R.string.tag_error_duplicate,
                                                    result.existingName,
                                                )
                                    TagCreateResult.Reserved ->
                                        draftError =
                                            context.resources
                                                .getString(R.string.tag_error_reserved)
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.add_tag)) }
                }
            }
        }
    }
}
