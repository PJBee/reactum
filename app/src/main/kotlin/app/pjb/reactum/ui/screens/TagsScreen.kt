// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pjb.reactum.lib.compose.icons.HeroiconsSparkles
import app.pjb.reactum.lib.compose.model.TagUiModel
import app.pjb.reactum.ui.tags.TagViewModel
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Delete
import com.composables.icons.materialsymbols.rounded.Edit
import com.composables.icons.materialsymbols.rounded.Label
import org.koin.androidx.compose.koinViewModel

private fun deleteSharedKey(tagId: Long) = "delete-tag-$tagId"
private fun renameSharedKey(tagId: Long) = "rename-tag-$tagId"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TagsScreen(
    modifier: Modifier = Modifier,
    viewModel: TagViewModel = koinViewModel(),
) {
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val smartTags by viewModel.smartTags.collectAsStateWithLifecycle()

    var tagPendingDelete by remember { mutableStateOf<TagUiModel?>(null) }
    var tagPendingRename by remember { mutableStateOf<TagUiModel?>(null) }

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "Smart Tags",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
            SmartTagChipRow(smartTags)

            Divider(
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Text(
                text = "Tags",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
            UserTagsList(
                tags = tags,
                deletingTagId = tagPendingDelete?.id,
                renamingTagId = tagPendingRename?.id,
                onRename = { tagPendingRename = it },
                onDelete = { tagPendingDelete = it },
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        RenameTagDialog(
            tag = tagPendingRename,
            onConfirm = { newName ->
                tagPendingRename?.let { viewModel.renameAsync(it.id, newName.trim()) }
                tagPendingRename = null
            },
            onDismiss = { tagPendingRename = null },
        )

        DeleteTagDialog(
            tag = tagPendingDelete,
            onConfirm = {
                tagPendingDelete?.let { viewModel.deleteAsync(it.id) }
                tagPendingDelete = null
            },
            onDismiss = { tagPendingDelete = null },
        )
    }
}

@Composable
private fun SmartTagChipRow(smartTags: List<TagUiModel>, modifier: Modifier = Modifier) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(horizontal = 16.dp),
    ) {
        items(smartTags, key = { it.id }) { tag ->
            AssistChip(
                onClick = {},
                label = {
                    Text("${tag.name} (${tag.imageCount})")
                },
                leadingIcon = {
                    Icon(
                        HeroiconsSparkles,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SharedTransitionScope.UserTagsList(
    tags: List<TagUiModel>,
    deletingTagId: Long?,
    renamingTagId: Long?,
    onRename: (TagUiModel) -> Unit,
    onDelete: (TagUiModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val userTags = remember(tags) { tags.filter { !it.isSmart } }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        userTags.forEachIndexed { index, tag ->
            ListItem(
                onClick = {},
                modifier = Modifier.padding(horizontal = 16.dp),
                shapes = ListItemDefaults.segmentedShapes(index = index, count = userTags.size),
                colors = ListItemDefaults.segmentedColors(),
                elevation = ListItemDefaults.elevation(),
                content = {
                    Text(
                        tag.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        tag.imageCount.let { if (it == 1) "1 image" else "$it images" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                leadingContent = {
                    Icon(
                        MaterialSymbols.Rounded.Label,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                trailingContent = {
                    val circularShape = IconButtonShapes(
                        shape = MaterialShapes.Circle.toShape(),
                        pressedShape = MaterialShapes.Circle.toShape(),
                    )
                    val deleteInteraction = remember { MutableInteractionSource() }
                    ButtonGroup(
                        overflowIndicator = { menuState ->
                            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                        },
                    ) {
                        customItem(
                            buttonGroupContent = {
                                Box(
                                    modifier = Modifier.requiredSize(40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // Reserves the rename button's footprint; kept out of the
                                    // a11y tree since alpha(0f) alone leaves it focusable.
                                    FilledTonalIconButton(
                                        onClick = {},
                                        enabled = false,
                                        shapes = circularShape,
                                        modifier = Modifier
                                            .requiredSize(40.dp)
                                            .alpha(0f)
                                            .clearAndSetSemantics {},
                                    ) {
                                        Icon(MaterialSymbols.Rounded.Edit, contentDescription = null)
                                    }
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = tag.id != renamingTagId,
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                    ) {
                                        FilledTonalIconButton(
                                            onClick = { onRename(tag) },
                                            shapes = circularShape,
                                            modifier = Modifier
                                                .requiredSize(40.dp)
                                                .sharedBounds(
                                                    rememberSharedContentState(key = renameSharedKey(tag.id)),
                                                    animatedVisibilityScope = this@AnimatedVisibility,
                                                ),
                                        ) {
                                            Icon(
                                                MaterialSymbols.Rounded.Edit,
                                                contentDescription = "Rename tag ${tag.name}",
                                            )
                                        }
                                    }
                                }
                            },
                            menuContent = { menuState ->
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    leadingIcon = { Icon(MaterialSymbols.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        menuState.dismiss()
                                        onRename(tag)
                                    },
                                )
                            },
                        )
                        customItem(
                            buttonGroupContent = {
                                // The trash button is the start of the container transform: hide it
                                // while its dialog is showing so the shared bounds can morph into it.
                                // An invisible placeholder keeps the slot's width reserved so the
                                // rename button doesn't slide over once the trash morphs away.
                                Box(
                                    modifier = Modifier.requiredSize(40.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // Reserves the trash button's footprint; kept out of the
                                    // a11y tree since alpha(0f) alone leaves it focusable.
                                    FilledTonalIconButton(
                                        onClick = {},
                                        enabled = false,
                                        shapes = circularShape,
                                        modifier = Modifier
                                            .requiredSize(40.dp)
                                            .alpha(0f)
                                            .clearAndSetSemantics {},
                                    ) {
                                        Icon(MaterialSymbols.Rounded.Delete, contentDescription = null)
                                    }
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = tag.id != deletingTagId,
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                    ) {
                                        FilledTonalIconButton(
                                            onClick = { onDelete(tag) },
                                            interactionSource = deleteInteraction,
                                            shapes = circularShape,
                                            modifier = Modifier
                                                .requiredSize(40.dp)
                                                .sharedBounds(
                                                    rememberSharedContentState(key = deleteSharedKey(tag.id)),
                                                    animatedVisibilityScope = this@AnimatedVisibility,
                                                ),
                                        ) {
                                            Icon(
                                                MaterialSymbols.Rounded.Delete,
                                                contentDescription = "Delete tag ${tag.name}",
                                            )
                                        }
                                    }
                                }
                            },
                            menuContent = { menuState ->
                                DropdownMenuItem(
                                    text = { Text("Delete") },
                                    leadingIcon = { Icon(MaterialSymbols.Rounded.Delete, contentDescription = null) },
                                    onClick = {
                                        menuState.dismiss()
                                        onDelete(tag)
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.RenameTagDialog(
    tag: TagUiModel?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = tag != null, onBack = onDismiss)

    AnimatedVisibility(
        visible = tag != null,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f),
                content = {},
            )
        }
    }

    AnimatedContent(
        targetState = tag,
        transitionSpec = { fadeIn(tween(90)) togetherWith fadeOut(tween(90)) },
        label = "renameTagDialog",
    ) { currentTag ->
        if (currentTag != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 40.dp)
                        .sharedBounds(
                            rememberSharedContentState(key = renameSharedKey(currentTag.id)),
                            animatedVisibilityScope = this@AnimatedContent,
                            clipInOverlayDuringTransition = OverlayClip(MaterialTheme.shapes.large),
                        ),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "Rename \"${currentTag.name}\"",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        var textFieldValue by remember(currentTag.id) {
                            mutableStateOf(TextFieldValue(currentTag.name, TextRange(currentTag.name.length)))
                        }
                        val focusRequester = remember { FocusRequester() }
                        LaunchedEffect(currentTag.id) {
                            focusRequester.requestFocus()
                            textFieldValue = textFieldValue.copy(selection = TextRange(0, textFieldValue.text.length))
                        }
                        OutlinedTextField(
                            value = textFieldValue,
                            onValueChange = { textFieldValue = it },
                            label = { Text("Tag name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (textFieldValue.text.isNotBlank()) onConfirm(textFieldValue.text)
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                                .focusRequester(focusRequester),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel")
                            }
                            TextButton(
                                onClick = { onConfirm(textFieldValue.text) },
                                enabled = textFieldValue.text.isNotBlank(),
                            ) { Text("Rename") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.DeleteTagDialog(
    tag: TagUiModel?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Dismiss on system back while the dialog is showing.
    BackHandler(enabled = tag != null, onBack = onDismiss)

    // Scrim fades in/out independently of the morphing container.
    AnimatedVisibility(
        visible = tag != null,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f),
                content = {},
            )
        }
    }

    // The dialog container is the end of the transform, keyed to the same tag as its trash icon.
    AnimatedContent(
        targetState = tag,
        transitionSpec = { fadeIn(tween(90)) togetherWith fadeOut(tween(90)) },
        label = "deleteTagDialog",
    ) { currentTag ->
        if (currentTag != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 40.dp)
                        .sharedBounds(
                            rememberSharedContentState(key = deleteSharedKey(currentTag.id)),
                            animatedVisibilityScope = this@AnimatedContent,
                            clipInOverlayDuringTransition = OverlayClip(MaterialTheme.shapes.large),
                        ),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "Delete \"${currentTag.name}\"?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Are you sure you want to delete this tag?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel")
                            }
                            TextButton(onClick = onConfirm) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}
