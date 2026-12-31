package app.pjb.reactum.ui.debug

import android.annotation.SuppressLint
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ContentInfoCompat
import androidx.core.view.OnReceiveContentListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.pjb.reactum.R
import app.pjb.reactum.keyboardui.ReactumImageLoader
import app.pjb.reactum.ui.ime.currentImePackage
import app.pjb.reactum.ui.ime.isReactumImeDefault
import app.pjb.reactum.ui.ime.isReactumImeEnabled
import app.pjb.reactum.ui.ime.keyboardSettingsIntent
import app.pjb.reactum.ui.ime.showInputMethodPicker
import app.pjb.reactum.ui.library.debugHook
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import androidx.core.view.inputmethod.EditorInfoCompat as CoreEditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat as CoreInputConnectionCompat

/**
 * Debug-only end-to-end harness for the real IME (BuildConfig.DEBUG-gated at every entry
 * point). The field is a real `EditText` hosted via [androidx.compose.ui.viewinterop.AndroidView]:
 * a plain Compose `TextField` cannot declare `EditorInfo.contentMimeTypes`, so it would
 * never take the IME's primary CommitContent path. This field overrides
 * `onCreateInputConnection`, declares the image wildcard via `EditorInfoCompat.setContentMimeTypes`,
 * bridges through `InputConnectionCompat.createWrapper`, and receives commits through
 * `ViewCompat.setOnReceiveContentListener` — the Android Developers receive-rich-content
 * pattern. Tapping an image in the real keyboard
 * appends it to the committed strip; this screen renders no grid and inserts nothing itself.
 */
@Composable
fun KeyboardTestScreen(onBack: () -> Unit) {
    val activity = checkNotNull(LocalActivity.current)
    val context = LocalContext.current
    ScreenExitImeGuard()
    val status = rememberImeStatus()
    var fieldFocused by remember { mutableStateOf(false) }
    val committed = remember { mutableStateListOf<CommittedImage>() }

    Scaffold(
        // Variant C §2: surfaceContainer canvas + matching small bar (seamless); the drop
        // target below lifts to surfaceBright.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                // Variant C §4.8: resting bar color = page canvas.
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                title = {
                    Text(
                        stringResource(R.string.keyboard_test_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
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
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    .semantics { testTag = "keyboard-test-screen" }
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.keyboard_test_supporting),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusSection(
                enabled = status.enabled,
                isDefault = status.isDefault,
                fieldFocused = fieldFocused,
                connectedPackage = status.connectedPackage,
                onChangeKeyboard = { openImePicker(context) },
                onOpenSettings = { activity.startActivity(keyboardSettingsIntent()) },
            )
            ImageField(onCommitted = { committed.add(it) }, onFocusChanged = { fieldFocused = it })
            CommittedSection(committed = committed, onClear = { committed.clear() })
        }
    }
}

@Composable
private fun StatusSection(
    enabled: Boolean,
    isDefault: Boolean?,
    fieldFocused: Boolean,
    connectedPackage: String?,
    onChangeKeyboard: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusRow(
            label = stringResource(R.string.keyboard_test_enabled_label),
            value =
                stringResource(
                    if (enabled) R.string.keyboard_status_enabled else R.string.keyboard_status_disabled,
                ),
        )
        StatusRow(
            label = stringResource(R.string.keyboard_test_default_label),
            value =
                when (isDefault) {
                    true -> stringResource(R.string.keyboard_status_default_active)
                    false -> stringResource(R.string.keyboard_status_default_inactive)
                    null -> stringResource(R.string.keyboard_test_unknown)
                },
        )
        StatusRow(
            label = stringResource(R.string.keyboard_test_focused_label),
            value =
                if (fieldFocused) {
                    stringResource(R.string.keyboard_status_focused)
                } else {
                    stringResource(R.string.keyboard_status_not_focused)
                },
        )
        StatusRow(
            label = stringResource(R.string.keyboard_test_connected_label),
            value = connectedPackage ?: stringResource(R.string.keyboard_test_none),
        )
        // Owner refinements (2026-12-31): row right-aligned; the picker control is a round
        // filled button in the settings button's container colors, immediately right.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.semantics { testTag = "keyboard-test-open-settings" },
            ) {
                Text(stringResource(R.string.keyboard_test_open_settings))
            }
            KeyboardPickerButton(onChangeKeyboard = onChangeKeyboard)
        }
    }
}

/** Round filled "Change keyboard" button: same container/content colors as the adjacent
 * settings button, stock keyboard glyph, 48dp target; opens the system input-method
 * picker (owner refinement 2026-12-31). */
@Composable
private fun KeyboardPickerButton(onChangeKeyboard: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .semantics { testTag = "keyboard-test-change-keyboard" }
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    onClick = onChangeKeyboard,
                    role = Role.Button,
                    indication = ripple(focusRingShape = CircleShape),
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.Keyboard,
            contentDescription = stringResource(R.string.keyboard_test_change_keyboard),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun CommittedSection(
    committed: List<CommittedImage>,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val insertedCount = committed.size
            Text(
                text =
                    LocalContext.current.resources
                        .getQuantityString(R.plurals.keyboard_test_inserted_count, insertedCount, insertedCount),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = onClear,
                enabled = committed.isNotEmpty(),
                modifier = Modifier.semantics { testTag = "keyboard-test-clear" },
            ) {
                Text(stringResource(R.string.keyboard_test_clear))
            }
        }
        committed.lastOrNull()?.let { last ->
            Text(
                text =
                    stringResource(
                        R.string.keyboard_test_last_inserted,
                        last.label,
                        last.mimeType,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (committed.isEmpty()) {
            Text(
                text = stringResource(R.string.keyboard_test_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            CommittedStrip(committed)
        }
    }
}

private data class ImeStatusState(
    val enabled: Boolean,
    val isDefault: Boolean?,
    val connectedPackage: String?,
)

/** Live IME status: enabling an IME is a privileged system action with no observable
 * signal back into the app, so poll the status sources (same 500ms cadence as the
 * library banner poll). */
@Composable
private fun rememberImeStatus(): ImeStatusState {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(context.isReactumImeEnabled()) }
    var isDefault by remember { mutableStateOf<Boolean?>(context.isReactumImeDefault()) }
    var connectedPackage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            enabled = context.isReactumImeEnabled()
            isDefault = context.isReactumImeDefault()
            connectedPackage = context.currentImePackage()
            delay(IME_STATUS_POLL_INTERVAL_MS)
        }
    }
    return ImeStatusState(enabled, isDefault, connectedPackage)
}

@Composable
private fun CommittedStrip(committed: List<CommittedImage>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Key on the per-commit event id, not the content URI: the same image can be
        // committed repeatedly, and LazyList measurement throws on a repeatable key.
        items(committed, key = { it.id }) { image ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AsyncImage(
                    model = image.uri,
                    contentDescription = image.label,
                    imageLoader = ReactumImageLoader.get(LocalContext.current),
                    modifier =
                        Modifier
                            .size(COMMITTED_THUMBNAIL_DP.dp)
                            .clip(MaterialTheme.shapes.medium),
                )
                Text(
                    text = image.label,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class CommittedImage(
    val id: Long,
    val uri: Uri,
    val label: String,
    val mimeType: String,
)

@Composable
private fun StatusRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ImageField(
    onCommitted: (CommittedImage) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val hint = stringResource(R.string.keyboard_test_field_hint)
    AndroidView(
        factory = { ctx -> ImageEditText(ctx, hint) },
        update = { view ->
            view.onCommitted = onCommitted
            view.onFocusChanged = onFocusChanged
        },
        modifier =
            Modifier
                .fillMaxWidth()
                // ≥4 lines at bodyLarge line height (~24dp) + 32dp vertical padding, so
                // the field reads as a drop target, not a single-line input.
                .heightIn(min = FIELD_MIN_HEIGHT_DP.dp)
                // Variant C §2: surfaceBright so the drop target reads on the page canvas.
                .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.medium)
                .semantics {
                    testTag = "keyboard-test-field"
                    contentDescription = hint
                },
    )
}

/**
 * Multiline field that accepts image commits from the real IME. Plain `EditText` is
 * deliberate: the app has no AppCompat dependency, and this view owns no AppCompat
 * theme resources. Callbacks are mutable so AndroidView's `update` can refresh them
 * on every recomposition without recreating the view.
 */
@SuppressLint("AppCompatCustomView")
private class ImageEditText(
    context: android.content.Context,
    hint: CharSequence,
) : EditText(context) {
    var onCommitted: (CommittedImage) -> Unit = {}
    var onFocusChanged: (Boolean) -> Unit = {}

    // Monotonic per-commit event id (see CommittedStrip's key comment).
    private var nextCommittedId = 0L

    init {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        isSingleLine = false
        // The field is an image drop target, not a text input: hide the caret. Public
        // API; effective visibility is `cursorVisible && !imeConsumingInput`, so it
        // stays hidden while the IME is connected. The editable input type is kept
        // because the framework only auto-shows the IME on touch for text-editable
        // fields (TextView gates showSoftInput on isTextEditable()).
        isCursorVisible = false
        this.hint = hint
        // Center the hint (the field's only visible content: images arrive via the
        // receive-content listener, never as text) in the box instead of the
        // default top-start alignment.
        gravity = Gravity.CENTER
        // 16dp field padding mirrors the search field's inner padding; density
        // conversion keeps it exact at any screen density.
        val px = (FIELD_PADDING_DP * resources.displayMetrics.density).toInt()
        setPadding(px, px, px, px)
        background = null
        onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus -> onFocusChanged(hasFocus) }
        // Unified rich-content entry point: the keyboard commit, paste, and drag all
        // arrive here. URI items are handled (and consumed); anything else falls
        // through to the platform default. Read permission for content URIs is
        // granted automatically by the platform for listener payloads.
        ViewCompat.setOnReceiveContentListener(
            this,
            arrayOf(ACCEPTED_IMAGE_MIME),
            object : OnReceiveContentListener {
                override fun onReceiveContent(
                    view: View,
                    contentInfo: ContentInfoCompat,
                ): ContentInfoCompat? {
                    val split = contentInfo.partition { item -> item.uri != null }
                    split.first.clip.let { clipData ->
                        val description = clipData.description
                        repeat(clipData.itemCount) { index ->
                            clipData.getItemAt(index).uri?.let { uri ->
                                onCommitted(
                                    CommittedImage(
                                        id = ++nextCommittedId,
                                        uri = uri,
                                        label =
                                            description.label
                                                ?.toString()
                                                ?.ifBlank { null }
                                                ?: context.getString(R.string.keyboard_test_default_image_label),
                                        // ClipDescription exposes mimes by index, not as an array.
                                        mimeType =
                                            if (description.mimeTypeCount > 0) {
                                                description.getMimeType(0)
                                            } else {
                                                UNKNOWN_MIME
                                            },
                                    ),
                                )
                            }
                        }
                    }
                    return split.second
                }
            },
        )
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val ic = super.onCreateInputConnection(outAttrs) ?: return null
        // Declares image acceptance to the IME before it reads the EditorInfo, so
        // Reactum's FieldState takes the AcceptsImages (CommitContent) path instead
        // of the clipboard fallback.
        CoreEditorInfoCompat.setContentMimeTypes(outAttrs, arrayOf(ACCEPTED_IMAGE_MIME))
        return CoreInputConnectionCompat.createWrapper(this, ic, outAttrs)
    }
}

// Cadence of the status poll; mirrors LibraryScreen's IME_STATUS_POLL_INTERVAL_MS.
private const val IME_STATUS_POLL_INTERVAL_MS = 500L

// Declared to the IME via EditorInfoCompat.setContentMimeTypes; "image/*" is the
// wildcard FieldAcceptance.isImageMime() accepts for the AcceptsImages path.
private const val ACCEPTED_IMAGE_MIME = "image/*"

// Square thumbnail side in dp, matching the preview grid's 72dp tile footprint.
private const val COMMITTED_THUMBNAIL_DP = 72

private const val FIELD_MIN_HEIGHT_DP = 160
private const val FIELD_PADDING_DP = 16
private const val UNKNOWN_MIME = "unknown"

/**
 * Test seam for the screen-exit IME hide (debug builds only, [debugHook]): tests set
 * [imeHideSink] to observe the dispose path without a real IME.
 */
internal object KeyboardTestHooks {
    @Volatile
    var imeHideSink: ((View) -> Unit)? = null

    /** Test seam for the "Change keyboard" button: tests observe the tap without a
     * real system picker overlay (same sink pattern as [imeHideSink]). */
    @Volatile
    var imePickerSink: (() -> Unit)? = null
}

/** Open the system input-method picker; tests intercept via the [KeyboardTestHooks]
 * sink seam (debug builds only), production falls through to the platform call. */
private fun openImePicker(context: android.content.Context) {
    debugHook { KeyboardTestHooks.imePickerSink }?.invoke() ?: context.showInputMethodPicker()
}

/** Retract the IME over the whole window when this screen is disposed. */
private fun hideImeOnExit(view: View) {
    ViewCompat.getWindowInsetsController(view)?.hide(WindowInsetsCompat.Type.ime())
}

/**
 * Owner bug (2026-12-31): leaving this screen via any pop path (toolbar arrow,
 * system back, nav pop) left the Reactum IME on screen over the previous screen:
 * the disposed EditText never closed its input connection, so IMS kept the IME
 * window served and shown. Clear focus and hide the IME on dispose so every
 * exit path retracts it.
 */
@Composable
private fun ScreenExitImeGuard() {
    val hostView = LocalView.current
    DisposableEffect(Unit) {
        onDispose {
            hostView.clearFocus()
            debugHook { KeyboardTestHooks.imeHideSink }?.invoke(hostView)
                ?: hideImeOnExit(hostView)
        }
    }
}
