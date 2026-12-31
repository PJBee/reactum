package app.pjb.reactum.ui.tags

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * FAB spawn row: materializes at the END (append at max+1 order) with the field focused;
 * inline validation errors, never a dialog. Creation routes through the repository's ONE
 * entry point ([LibraryRepository.createTag]) with inline trim/non-empty/
 * case-insensitive-duplicate errors (settled spec planning/tag-design-2026-12-27.md).
 *
 * Stateless UI: all spawn state ([draft], [draftError], the field's interaction source and
 * focus, and the [scope] the createTag coroutine runs in) is parent-owned at screen scope —
 * a LazyList item is disposed off-screen, and state/coroutines must not die with it (an
 * abandoned draft survives scrolling away; an in-flight create is never cancelled by a
 * dispose). [focusRequester] is the parent's (list) focus requester so the spawn can request
 * focus and scroll itself into view when the IME opens.
 */
@Composable
// Extracted verbatim from TagManagerScreen (L7 sweep): same body, same suppression the
// inline spawn item carried — one cohesive animated spawn card with inline validation.
@Suppress("LongMethod")
internal fun TagSpawnCard(
    spawning: Boolean,
    /** Cancels the spawn: closes the card and clears draft + error (parent-owned state). */
    onSpawnClosed: () -> Unit,
    draft: String,
    /** Typing: sets the draft AND clears any prior error (parent-owned, verbatim behavior). */
    onDraftChange: (String) -> Unit,
    draftError: String?,
    onDraftErrorChange: (String?) -> Unit,
    spawnInteractionSource: MutableInteractionSource,
    spawnFocused: Boolean,
    focusRequester: FocusRequester,
    imeDefault: Boolean,
    scope: CoroutineScope,
    repository: LibraryRepository,
) {
    val context = LocalContext.current
    // Motion pass 2026-12-30: token specs replace the hand-rolled spring (repo rule:
    // never hand-roll damping constants; reduced motion auto-snaps via duration scale).
    AnimatedVisibility(
        visible = spawning,
        enter =
            expandVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
        exit =
            shrinkVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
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
                    onValueChange = onDraftChange,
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
                        onClick = onSpawnClosed,
                    ) { Text(stringResource(android.R.string.cancel)) }
                    TextButton(
                        modifier = Modifier.semantics { testTag = "tag-new-confirm" },
                        onClick = {
                            scope.launch {
                                when (val result = repository.createTag(draft)) {
                                    is TagCreateResult.Created -> onSpawnClosed()
                                    TagCreateResult.Blank ->
                                        onDraftErrorChange(context.resources.getString(R.string.tag_error_blank))
                                    is TagCreateResult.Duplicate ->
                                        onDraftErrorChange(
                                            context.resources.getString(
                                                R.string.tag_error_duplicate,
                                                result.existingName,
                                            ),
                                        )
                                    TagCreateResult.Reserved ->
                                        onDraftErrorChange(context.resources.getString(R.string.tag_error_reserved))
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.add_tag)) }
                }
            }
        }
    }
}
