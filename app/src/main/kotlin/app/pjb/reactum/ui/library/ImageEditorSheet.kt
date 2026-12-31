package app.pjb.reactum.ui.library

import android.animation.ValueAnimator
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.keyboardui.ExpressiveTagChip
import app.pjb.reactum.keyboardui.ReactumImageLoader
import app.pjb.reactum.ui.ime.ImeHelperStrip
import app.pjb.reactum.ui.ime.openImePicker
import app.pjb.reactum.ui.reactumImeDefault
import coil3.compose.AsyncImage

/** Max sheet height as a fraction of the window: the info/edit sheet wraps its content and
 * caps at this share so a full screen of scrim-less sheet (and its dead drag zone) never
 * happens; the remaining quarter keeps the scrim + underlying library visible as context. */
private const val SHEET_MAX_HEIGHT_FRACTION = 0.75f

/**
 * Unified import/edit surface (Task 2.6): aspect-fit preview, name, tag chips, new-tag field.
 * INFO mode shows read-only state and morphs into the editable form on [info-edit] tap —
 * one instance, no close/reopen, no stacked sheets.
 *
 * Motion (TODO 9): the sheet pops in by sliding up from below the bottom screen edge with
 * the theme's default spatial spring — the overshoot past rest is the "pop"; reduced motion
 * snaps it in. Dismissal keeps M3's defaults (drag-down animates, scrim/back snap).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Compose surface: cohesive morph-in-place sheet by design
fun ImageEditorSheet(
    mode: ImageEditorMode,
    previewUri: Uri,
    initialName: String,
    existingTags: List<UnifiedTag>,
    initialTags: Set<String>,
    onConfirm: (name: String, tags: List<String>) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    // Morph-in-place: one sheet instance flips between read-only and editable state.
    // Saveable so rotation/process recreation keeps the form (morph state + typed
    // values) instead of snapping back to read-only with a blank name.
    var editing by rememberSaveable(mode) { mutableStateOf(mode == ImageEditorMode.CREATE) }
    var name by rememberSaveable(mode) { mutableStateOf(initialName) }
    var newTag by rememberSaveable(mode) { mutableStateOf("") }
    // Settled spec: the + field validates inline (trim/non-empty/case-insensitive dup against
    // the manual chips AND the reserved smart names) before appending; persistence still routes
    // through the repository's ONE entry point via onConfirm → setTags → createTag.
    var newTagError by rememberSaveable(mode) { mutableStateOf<String?>(null) }
    var selected by rememberSaveable(mode) { mutableStateOf(initialTags.toSet()) }
    // Decision 6: smart-tag names are reserved (criteria-driven membership) — hidden from the
    // picker. The + field still creates manual tags. Locally mutable list: the + button
    // appends fresh chips (selected) in place.
    var tags by rememberSaveable(mode) {
        mutableStateOf(existingTags.filter { it.kind == UnifiedTag.Kind.Manual }.map { it.name })
    }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    // Manual (non-smart) tag names from the latest persisted state.
    fun manualTagNames(): List<String> = existingTags.filter { it.kind == UnifiedTag.Kind.Manual }.map { it.name }

    /** Re-seed the editable form from the latest persisted params (edit entry / cancel). */
    fun restoreInitial() {
        name = initialName
        newTag = ""
        newTagError = null
        selected = initialTags.toSet()
        tags = manualTagNames()
    }
    val newTagInteractionSource = remember { MutableInteractionSource() }
    // Settled spec decision 7: BOTH editor-sheet text fields (name + new tag) track focus —
    // the IME helper strip shows above whichever is focused under the Reactum-default paradox.
    val nameInteractionSource = remember { MutableInteractionSource() }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            confirmButton = {
                TextButton(
                    modifier = Modifier.semantics { testTag = "confirm-delete" },
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            title = { Text(stringResource(R.string.delete_confirm_one)) },
        )
    }

    // Start expanded: a Hidden default re-animates on every recreation, and an
    // interrupted entry animation could dismiss the sheet (finish() in share-in).
    // (This M3 build's rememberModalBottomSheetState has no initialValue parameter.)
    val sheetState: SheetState =
        remember {
            SheetState(
                skipPartiallyExpanded = true,
                positionalThreshold = { 0.5f },
                velocityThreshold = { 125f },
                initialValue = SheetValue.Expanded,
            )
        }
    val motionScheme = MaterialTheme.motionScheme
    // Expressive pop-in (TODO 9): slide up from below the bottom screen edge with the
    // theme's spatial spring — the overshoot past rest is the "pop". translationY is a
    // draw-only transform, so it never affects layout or hit-testing: the sheet stays
    // interactive and correctly positioned mid-animation. Reduced motion snaps in.
    val entrance = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        if (ValueAnimator.areAnimatorsEnabled()) {
            entrance.animateTo(1f, motionScheme.defaultSpatialSpec())
        } else {
            entrance.snapTo(1f)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier =
            Modifier
                .onSizeChanged { sheetHeightPx = it.height }
                .graphicsLayer { translationY = sheetHeightPx * (1f - entrance.value) },
        sheetState = sheetState,
    ) {
        // Wrap-content, height-capped sheet: the body must NOT weight-expand to the full
        // window (a full-height sheet parks its Expanded anchor at offset 0 and leaves a
        // huge empty scroll viewport, which made the first ~60dp of a drag-down dead and
        // oversized the canvas area). BoxWithConstraints supplies the window height for
        // the cap; 0.75 keeps a quarter of the screen visible as scrim/context cue.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sheetCap =
                with(LocalDensity.current) {
                    (constraints.maxHeight * SHEET_MAX_HEIGHT_FRACTION).toDp()
                }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = sheetCap)
                        .padding(16.dp)
                        .semantics { testTag = "info-sheet" },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Info→edit morph: matching AnimatedContent specs (expressive spatial, guide §3).
                val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
                val morph = SizeTransform(clip = false) { _, _ -> spatial }
                Column(
                    // fill = false: the body takes its content height when it fits under the
                    // cap (compact sheet) and only grows to the capped remainder — scrolling —
                    // when the content is taller (edit form on small/landscape windows).
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = previewUri,
                        contentDescription = initialName.ifBlank { null },
                        imageLoader = ReactumImageLoader.get(LocalContext.current),
                        contentScale = ContentScale.Fit,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .semantics { testTag = "editor-preview" },
                    )
                    AnimatedContent(
                        targetState = editing,
                        transitionSpec = {
                            ContentTransform(
                                targetContentEnter = fadeIn(),
                                initialContentExit = fadeOut(),
                                sizeTransform = morph,
                            )
                        },
                    ) { isEditing ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val context = LocalContext.current
                            val nameFocused by nameInteractionSource.collectIsFocusedAsState()
                            // Settled spec decision 8: strip above the FOCUSED field (the name
                            // field), not page-top. Show/hide motion lives in the strip itself.
                            ImeHelperStrip(
                                visible =
                                    isEditing &&
                                        nameFocused &&
                                        reactumImeDefault(context) == true,
                                onPick = {
                                    val sink = debugHook { LibraryScreenHooks.imePickerSink }
                                    if (sink != null) sink() else context.openImePicker()
                                },
                            )
                            // Name slot: fixed 64dp (measured OutlinedTextField height) in BOTH modes so the
                            // morph keeps the rhythm — info shows the name text in the same slot.
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(64.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (isEditing) {
                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it },
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .semantics { testTag = "edit-name" },
                                        label = { Text(stringResource(R.string.edit_name_label)) },
                                        singleLine = true,
                                        interactionSource = nameInteractionSource,
                                    )
                                } else {
                                    // Anchored read-only name: label above the value, same 64dp slot.
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = stringResource(R.string.edit_name_label),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        // Local `name`, not initialName: Save/Cancel sync it
                                        // to the just-saved / reverted value, so INFO shows
                                        // that immediately instead of waiting on the flow.
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                tags.forEach { tag ->
                                    // Variant C emphasis + motion-pass selection morph live in the
                                    // shared wrapper (keyboard-ui ExpressiveTagChip); read-mode
                                    // disabled chips keep the component defaults inside it.
                                    ExpressiveTagChip(
                                        selected = tag in selected,
                                        onClick = {
                                            if (!isEditing) return@ExpressiveTagChip
                                            val next = selected.toMutableSet()
                                            if (!next.add(tag)) next.remove(tag)
                                            selected = next.toSet()
                                        },
                                        enabled = isEditing,
                                        label = { Text(tag) },
                                        modifier = Modifier.semantics { testTag = "edit-tag-chip-$tag" },
                                    )
                                }
                            }
                            if (isEditing) {
                                // Settled spec decision 8: IME-helper strip above the focused field
                                // (the + new-tag field); `context` comes from the column scope above.
                                val newTagFocused by newTagInteractionSource.collectIsFocusedAsState()
                                ImeHelperStrip(
                                    visible =
                                        newTagFocused &&
                                            reactumImeDefault(context) == true,
                                    onPick = {
                                        val sink = debugHook { LibraryScreenHooks.imePickerSink }
                                        if (sink != null) sink() else context.openImePicker()
                                    },
                                )
                                OutlinedTextField(
                                    value = newTag,
                                    onValueChange = {
                                        newTag = it
                                        newTagError = null
                                    },
                                    interactionSource = newTagInteractionSource,
                                    isError = newTagError != null,
                                    supportingText =
                                        newTagError?.let { error ->
                                            {
                                                Text(
                                                    error,
                                                    modifier = Modifier.semantics { testTag = "edit-new-tag-error" },
                                                )
                                            }
                                        },
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .semantics { testTag = "edit-new-tag" },
                                    label = { Text(stringResource(R.string.edit_new_tag_label)) },
                                    singleLine = true,
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                val added = newTag.trim()
                                                val reserved =
                                                    existingTags.any {
                                                        it.kind == UnifiedTag.Kind.Smart &&
                                                            it.name.equals(added, ignoreCase = true)
                                                    }
                                                val duplicate =
                                                    added.isNotEmpty() &&
                                                        (tags.any { it.equals(added, ignoreCase = true) } || reserved)
                                                when {
                                                    added.isEmpty() ->
                                                        newTagError =
                                                            context.resources.getString(R.string.tag_error_blank)
                                                    reserved ->
                                                        newTagError =
                                                            context.resources.getString(R.string.tag_error_reserved)
                                                    duplicate ->
                                                        newTagError =
                                                            context.resources.getString(
                                                                R.string.tag_error_duplicate,
                                                                added,
                                                            )
                                                    else -> {
                                                        tags = tags + added
                                                        selected = selected.toMutableSet().apply { add(added) }.toSet()
                                                        newTag = ""
                                                    }
                                                }
                                            },
                                            modifier = Modifier.semantics { testTag = "add-tag" },
                                        ) {
                                            Icon(
                                                Icons.Filled.Add,
                                                contentDescription = stringResource(R.string.add_tag),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                // Action row pinned OUTSIDE the scroll body: always reachable; morphs with the body.
                // M3 end-aligned: destructive left, affirmative pair far right (Spacer weight absorbs).
                AnimatedContent(
                    targetState = editing,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(),
                            initialContentExit = fadeOut(),
                            sizeTransform = morph,
                        )
                    },
                ) { isEditing ->
                    if (isEditing) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    if (mode == ImageEditorMode.INFO) {
                                        // Discard unsaved edits and morph back to the
                                        // same sheet's read-only INFO state.
                                        restoreInitial()
                                        editing = false
                                    } else {
                                        onDismiss()
                                    }
                                },
                                modifier =
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .semantics { testTag = "edit-cancel" },
                            ) {
                                Text(stringResource(android.R.string.cancel))
                            }
                            Button(
                                onClick = {
                                    val confirmName = name.trim()
                                    val confirmTags =
                                        (selected + newTag.trim()).filter(String::isNotEmpty)
                                    onConfirm(confirmName, confirmTags)
                                    if (mode == ImageEditorMode.INFO) {
                                        // Persist, then morph back to read-only INFO
                                        // on the same sheet — do not dismiss it.
                                        // Sync local state to the just-saved values.
                                        name = confirmName.ifBlank { initialName }
                                        selected = confirmTags.toSet()
                                        tags = (tags + confirmTags).distinct()
                                        newTag = ""
                                        newTagError = null
                                        editing = false
                                    }
                                },
                                modifier =
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .semantics { testTag = "edit-confirm" },
                            ) {
                                Text(
                                    stringResource(
                                        if (mode == ImageEditorMode.CREATE) {
                                            R.string.import_action
                                        } else {
                                            R.string.action_save
                                        },
                                    ),
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (onDelete != null) {
                                TextButton(
                                    onClick = { confirmDelete = true },
                                    colors =
                                        ButtonDefaults.textButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error,
                                        ),
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .semantics { testTag = "info-delete" },
                                ) {
                                    Text(stringResource(R.string.action_delete))
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = {
                                    // Start from the latest persisted values, not
                                    // any stale local form state.
                                    restoreInitial()
                                    editing = true
                                },
                                modifier =
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .semantics { testTag = "info-edit" },
                            ) {
                                Text(stringResource(R.string.edit_action))
                            }
                        }
                    }
                }
            }
        }
    }
}
