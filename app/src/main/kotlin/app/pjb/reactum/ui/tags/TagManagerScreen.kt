package app.pjb.reactum.ui.tags

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.TagCreateResult
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.db.TagEntity
import app.pjb.reactum.ui.ime.ImeHelperStrip
import app.pjb.reactum.ui.ime.isReactumImeDefault
import app.pjb.reactum.ui.ime.openImePicker
import app.pjb.reactum.ui.library.LibraryScreenHooks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Tag manager (settled spec planning/tag-design-2026-12-27.md):
 * - smart tags: pinned read-only block (criteria-driven; renaming/deleting a row would not
 *   change membership — design decision 9).
 * - manual tags: calm rows (name + count), drag handle LEFT (manual order persists and
 *   drives chip order), trailing kebab → Rename/Delete (stable DropdownMenu; the spring
 *   lives on the anchor button, not the popup).
 * - FAB spawns an animated inline editable row at the end; creation routes through the
 *   repository's ONE entry point ([LibraryRepository.createTag]) with inline
 *   trim/non-empty/case-insensitive-duplicate errors.
 * - count-aware delete confirm retained.
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Compose surface: tag list with kebab menus, spawn row, dialogs
fun TagManagerScreen(onBack: () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val repository = remember { activity.getKoin().get<LibraryRepository>() }
    val scope = rememberCoroutineScope()
    // Management lists ALL smart tags: criteria are shown even when they match nothing. The
    // zero-match filter belongs to chips/filters (LibraryViewModel), not the management view.
    val tags by repository.observeAllTagsUnified(includeEmptySmartTags = true).collectAsState(initial = emptyList())
    val usage by repository.observeTagUsageCounts().collectAsState(initial = emptyMap())
    var pendingDelete by remember { mutableStateOf<Pair<TagEntity, Int>?>(null) }
    val pending = pendingDelete
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            confirmButton = {
                TextButton(
                    modifier = Modifier.semantics { testTag = "confirm-delete" },
                    onClick = {
                        pendingDelete = null
                        scope.launch { repository.deleteTag(pending.first.id) }
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            title = {
                Text(
                    LocalContext.current.resources
                        .getQuantityString(
                            R.plurals.delete_confirm_tag,
                            pending.second,
                            pending.first.name,
                            pending.second,
                        ),
                )
            },
        )
    }

    val smartTags = tags.filterIsInstance<UnifiedTag.Smart>()
    val manualTags = tags.filterIsInstance<UnifiedTag.Manual>()
    val listState = rememberLazyListState()
    // Manual order is the user's: a drag settle renumbers sortOrder 1..n in the new order
    // (the repository rewrites it in one transaction); chip rows (library + IME) read the
    // same listing, so chip order follows.
    // Snapshot of the manual rows for the drag callback: the callback is invoked from
    // pointer events between compositions, so it must not capture a stale list.
    val manualSnapshot by rememberUpdatedState(manualTags)
    val reorderState =
        rememberReorderableLazyListState(listState) { from, to ->
            // from/to are raw LazyListItemInfos: `.index` is the LAZYCOLUMN item index
            // (the smart label + smart card + spawn/spacer items occupy earlier slots),
            // NOT an index into manualTags. Map through the row KEYS (tag ids) instead;
            // drops that land outside the manual block (smart section, spawn row) no-op.
            val fromPos = manualSnapshot.indexOfFirst { it.entity.id == from.key }
            val toPos = manualSnapshot.indexOfFirst { it.entity.id == to.key }
            if (fromPos >= 0 && toPos >= 0) {
                val ordered = manualSnapshot.map { it.entity.id }.toMutableList()
                val moved = ordered.removeAt(fromPos)
                ordered.add(toPos, moved)
                // suspend callback: settle IN the callback (onMove must not return before
                // the move is applied), not fire-and-forget.
                repository.reorderTags(ordered)
            }
        }

    // Spawn-row state lives above the Scaffold: the FAB toggles it.
    var spawning by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var draftError by remember { mutableStateOf<String?>(null) }
    var renamingId by remember { mutableStateOf<Long?>(null) }
    // Rename inline error (blank / duplicate / reserved): the row STAYS in edit mode so
    // the user can correct the name — same validation as creation, via the repository.
    var renameError by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(spawning) {
        if (spawning) {
            focusRequester.requestFocus()
            // The IME opening shrinks the window; scroll the spawn card (last content
            // item after label + smart + manual rows) fully into view, not half-clipped.
            listState.animateScrollToItem(tags.size + 1)
        }
    }
    // Real focus on the spawn field (auto-focused above) drives the helper strip.
    val spawnInteractionSource = remember { MutableInteractionSource() }
    val spawnFocused by spawnInteractionSource.collectIsFocusedAsState()
    val context = LocalContext.current
    // Settled spec decision 8: Reactum-as-default-IME state; each text field shows the
    // helper strip adjacent to ITSELF when focused (see spawn card / ManualTagRow).
    val reactumImeDefault =
        (LibraryScreenHooks.imeDefaultOverride ?: context.isReactumImeDefault()) == true

    Scaffold(
        // Guide §2 / variant C: surfaceContainer canvas + matching large bar (seamless);
        // surfaceBright cards and the primary section label lift off the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                // Variant C §4.8: resting bar color = page canvas (seamless).
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                title = {
                    Text(
                        stringResource(R.string.tag_manager_title),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { spawning = true },
                modifier = Modifier.semantics { testTag = "add-tag-fab" },
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.tag_add))
            }
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxWidth(),
        ) {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // User override 2026-12-27: no "Smart" section label — the pinned smart card
                // reads on its own (top padding keeps it intentional at the list head).
                if (smartTags.isNotEmpty()) {
                    // Decision 9: the primaryContainer tint marks the criteria-driven section;
                    // pinned read-only block (no drag, no kebab).
                    item {
                        Surface(
                            // Variant C §2: card lifts to surfaceBright; smart rows inside keep
                            // their primaryContainer tint (user override 2026-12-27: no
                            // tertiary tint).
                            color = MaterialTheme.colorScheme.surfaceBright,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            Column {
                                smartTags.forEachIndexed { index, tag ->
                                    if (index > 0) HorizontalDivider()
                                    SmartTagRow(
                                        tag = tag,
                                        // Switch reports the NEW VISIBLE state; the model stores
                                        // the inverse (hiddenOnKeyboard).
                                        onToggleVisible = { visible ->
                                            scope.launch {
                                                repository.setSmartTagHiddenOnKeyboard(tag.name, !visible)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                // Guide §2 grouped list: rows sit in ONE rounded container look (dividers
                // between rows), drag handle left, kebab trailing.
                items(
                    items = manualTags,
                    key = { it.entity.id },
                    contentType = { "manual-tag" },
                ) { tag ->
                    // LazyItemScope member: springs the row into place when the list
                    // reorders (settled spec motion budget — stable API; the old
                    // animateItemPlacement name was superseded by animateItem).
                    val placementModifier = Modifier.animateItem()
                    ReorderableItem(reorderState, tag.entity.id) {
                        // draggableHandle is a ReorderableListItemScope member: build the
                        // handle modifier HERE (in scope) and hand it to the row.
                        val handleModifier = Modifier.draggableHandle()
                        ManualTagRow(
                            handleModifier = handleModifier,
                            tag = tag.entity,
                            count = usage[tag.entity.id] ?: 0,
                            renaming = renamingId == tag.entity.id,
                            onRenameStart = {
                                renameError = null
                                renamingId = tag.entity.id
                            },
                            onRenameCancel = {
                                renameError = null
                                renamingId = null
                            },
                            onRename = { newName ->
                                scope.launch {
                                    when (val result = repository.renameTag(tag.entity.id, newName)) {
                                        is TagCreateResult.Created -> {
                                            renameError = null
                                            renamingId = null
                                        }
                                        TagCreateResult.Blank ->
                                            renameError =
                                                context.resources.getString(R.string.tag_error_blank)
                                        is TagCreateResult.Duplicate ->
                                            renameError =
                                                context.resources
                                                    .getString(R.string.tag_error_duplicate, result.existingName)
                                        TagCreateResult.Reserved ->
                                            renameError =
                                                context.resources.getString(R.string.tag_error_reserved)
                                    }
                                }
                            },
                            renameError = renameError,
                            reactumImeDefault = reactumImeDefault,
                            onDelete = {
                                scope.launch {
                                    val count =
                                        repository
                                            .observeLibrary()
                                            .first()
                                            .count { tag.name in it.tags }
                                    pendingDelete = tag.entity to count
                                }
                            },
                            modifier =
                                placementModifier.background(MaterialTheme.colorScheme.surfaceBright),
                        )
                    }
                }
                // FAB spawn row: materializes at the END (append at max+1 order) with the
                // field focused; inline validation errors, never a dialog.
                item(key = "tag-spawn") {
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
                                if (reactumImeDefault && spawnFocused) {
                                    ImeHelperStrip(
                                        onPick = {
                                            val sink = LibraryScreenHooks.imePickerSink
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
                                            spawning = false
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
                                                        spawning = false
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
                // FAB clearance: the last row must be able to scroll above the button.
                item { Spacer(Modifier.heightIn(min = 88.dp)) }
            }
        }
    }
}

/**
 * Smart-tag row: name on the primaryContainer tint (user override 2026-12-27: no tertiary
 * tint — the sparkle IS the smart identity) with a decorative sparkle (AutoAwesome) icon.
 * Criteria-driven membership stays read-only (no drag/kebab/rename/delete — design
 * decision 9); the ONE exception is the trailing "Show on keyboard" visibility switch
 * (per-smart-tag visibility spec 2026-12-27) with its supporting caption. Leading seat
 * matches [ManualTagRow] exactly (row padding 8 + 24dp icon padded 8 + 8 gap → title at
 * 56dp) so smart and manual titles align column-to-column.
 */
@Composable
private fun SmartTagRow(
    tag: UnifiedTag.Smart,
    onToggleVisible: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                // Guide §2/§8: rows ≥72dp.
                .heightIn(min = 72.dp)
                .padding(horizontal = 8.dp)
                .semantics { testTag = "smart-tag-row-${tag.name}" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier =
                Modifier
                    .padding(8.dp)
                    .semantics { testTag = "smart-icon" },
        )
        // Name column keeps weight(1f) so smart/manual titles align (settled spec); the
        // supporting line marks the row's one writable control — the keyboard-visibility
        // switch (per-smart-tag visibility spec 2026-12-27). Read-only otherwise: no
        // kebab/handle/rename/delete (design decision 9).
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tag.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { testTag = "tag-title-${tag.name}" },
            )
            Text(
                text = stringResource(R.string.smart_tag_keyboard_visible),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.semantics { testTag = "smart-tag-keyboard-caption-${tag.name}" },
            )
        }
        val switchDescription = stringResource(R.string.smart_tag_keyboard_switch_desc, tag.name)
        Switch(
            checked = !tag.entity.hiddenOnKeyboard,
            onCheckedChange = onToggleVisible,
            modifier =
                Modifier.semantics {
                    testTag = "smart-tag-keyboard-switch-${tag.name}"
                    contentDescription = switchDescription
                },
        )
    }
}

/**
 * Calm manual row (settled spec): drag handle LEFT, name + count, trailing kebab →
 * Rename/Delete via the stable DropdownMenu (default popup animation = ship baseline;
 * the spring is the anchor button's scale). Rename morphs the row into an inline field.
 */
@Composable
@Suppress("LongMethod") // Compose surface: one calm row = handle + name/count + kebab menu + rename morph
private fun ManualTagRow(
    tag: TagEntity,
    count: Int,
    renaming: Boolean,
    renameError: String?,
    reactumImeDefault: Boolean,
    onRenameStart: () -> Unit,
    onRenameCancel: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    handleModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var text by remember(tag.id) { mutableStateOf(tag.name) }
    LaunchedEffect(renaming) { if (renaming) text = tag.name }
    // Settled spec decision 8: the strip sits above the RENAME field itself, on real focus.
    val renameInteractionSource = remember { MutableInteractionSource() }
    val renameFocused by renameInteractionSource.collectIsFocusedAsState()
    val context = LocalContext.current
    // Anchor spring: the kebab button scales slightly while its menu is open (stable APIs).
    val anchorScale by animateFloatAsState(
        targetValue = if (menuOpen) 1.15f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tag-kebab-anchor",
    )
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // Guide §2/§8: rows ≥72dp.
                .heightIn(min = 72.dp)
                .padding(horizontal = 8.dp)
                .semantics { testTag = "tag-row-${tag.name}" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (renaming) {
            // Column wrapper: helper strip (when the Reactum-default-IME paradox applies and
            // this field is focused) sits directly above the field — never page-top.
            Column(modifier = Modifier.weight(1f)) {
                if (reactumImeDefault && renameFocused) {
                    ImeHelperStrip(
                        onPick = {
                            val sink = LibraryScreenHooks.imePickerSink
                            if (sink != null) sink() else context.openImePicker()
                        },
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = renameError != null,
                    supportingText =
                        renameError?.let { error ->
                            { Text(error, modifier = Modifier.semantics { testTag = "tag-rename-error" }) }
                        },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .semantics { testTag = "tag-rename-${tag.name}" },
                    interactionSource = renameInteractionSource,
                )
            }
            TextButton(
                modifier = Modifier.semantics { testTag = "tag-save-${tag.name}" },
                onClick = { onRename(text.trim()) },
            ) { Text(stringResource(R.string.action_save)) }
            TextButton(onClick = onRenameCancel) { Text(stringResource(android.R.string.cancel)) }
        } else {
            Icon(
                Icons.Filled.DragHandle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    handleModifier
                        .padding(8.dp)
                        .semantics { testTag = "tag-drag-${tag.name}" },
            )
            Text(
                text = tag.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier
                        .weight(1f)
                        .semantics { testTag = "tag-title-${tag.name}" },
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { testTag = "tag-count-${tag.name}" },
            )
            // Box anchor: the DropdownMenu pops up UNDER the kebab icon instead of the row's
            // top-start (a direct Row child anchors to the row's left edge, dropping over
            // the next row's drag handle). The popup itself clamps inside the window.
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier =
                        Modifier
                            .graphicsLayer {
                                scaleX = anchorScale
                                scaleY = anchorScale
                            }.semantics { testTag = "tag-menu-${tag.name}" },
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.tag_menu))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tag_action_rename)) },
                        onClick = {
                            menuOpen = false
                            onRenameStart()
                        },
                        modifier = Modifier.semantics { testTag = "tag-menu-rename-${tag.name}" },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete)) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                        modifier = Modifier.semantics { testTag = "tag-menu-delete-${tag.name}" },
                    )
                }
            }
        }
    }
}
