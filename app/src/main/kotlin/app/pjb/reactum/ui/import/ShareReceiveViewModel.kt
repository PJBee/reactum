package app.pjb.reactum.ui.import

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pjb.reactum.data.ImportFailureKind
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.UnifiedTag
import app.pjb.reactum.data.firstStorageFailureKind
import app.pjb.reactum.data.import.ImageImporter
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Loaded-once state for the share-in entry point; [ready] gates the sheet. */
data class ShareReceiveUiState(
    val uri: Uri? = null,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val wallpaperColors: Boolean = false,
    val shareInMode: ShareInMode = ShareInMode.QUICK,
    val tags: List<UnifiedTag> = emptyList(),
    val ready: Boolean = false,
    val invalid: Boolean = false,
    /** Import resolved (success or failure) — the activity finishes when this flips. */
    val finished: Boolean = false,
    /** Import failed — the UI Toasts before finishing. */
    val importFailed: Boolean = false,
    /** First storage-classified failure kind (null when none) — drives the actionable storage
     * message ahead of the generic failure/counts copy (F-34). */
    val storageFailure: ImportFailureKind? = null,
    /** QUICK import counts for the finish Toast (imported / duplicates skipped / failed). */
    val importedCount: Int = 0,
    val duplicatesSkipped: Int = 0,
    val failedCount: Int = 0,
)

/**
 * Retains the pending share across configuration changes so [ShareReceiveActivity]
 * can call `setContent` synchronously instead of gating the whole UI on an async
 * settings/tags read that recreation would restart. The pending URI itself comes
 * from the re-delivered intent on recreation.
 *
 * Import resolution runs here (not in a composable effect): QUICK imports as soon
 * as settings load, and the [imported] guard prevents a double-import when the
 * activity is recreated mid-import. Finishing is signalled via state so the Toast
 * and `finish()` always run on the main thread.
 */
class ShareReceiveViewModel(
    private val settingsRepository: SettingsRepository,
    private val repository: LibraryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ShareReceiveUiState())
    val state: StateFlow<ShareReceiveUiState> = _state.asStateFlow()

    private var imported = false
    private var pendingUri: Uri? = null

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val tags = repository.observeAllTagsUnified().first()
            _state.value =
                _state.value.copy(
                    theme = settings.theme,
                    wallpaperColors = settings.wallpaperColors,
                    shareInMode = settings.shareInMode,
                    tags = tags,
                    ready = true,
                )
            if (_state.value.shareInMode == ShareInMode.QUICK) {
                pendingUri?.let { importSafely(it, ShareInMode.QUICK, dateName()) }
            }
        }
    }

    /** Call once per fresh intent (onCreate). Re-delivered intents on recreation are no-ops. */
    fun onIntent(intent: Intent) {
        val stream = intent.streamExtra()
        val mime = intent.type
        if (stream == null || mime == null || !mime.startsWith("image/")) {
            // Malformed share (any app can hit this exported entry): signal finish
            // instead of sitting on a blank screen.
            _state.value = _state.value.copy(invalid = true)
            return
        }
        if (_state.value.uri != stream) {
            pendingUri = stream
            _state.value = _state.value.copy(uri = stream)
        }
        // Ordering race: settings may already have resolved before the first
        // onIntent, so init's QUICK kickoff saw no pendingUri. The [imported]
        // guard keeps this single-shot.
        if (_state.value.ready && _state.value.shareInMode == ShareInMode.QUICK) {
            importSafely(stream, ShareInMode.QUICK, dateName())
        }
    }

    /** REVIEW sheet confirm: import with the user-chosen name/tags. */
    fun confirmReview(
        name: String,
        tags: List<String>,
    ) {
        pendingUri?.let { importSafely(it, ShareInMode.REVIEW, name.ifBlank { dateName() }, tags) }
    }

    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private fun importSafely(
        uri: Uri,
        mode: ShareInMode,
        nameOverride: String,
        tags: List<String> = emptyList(),
    ) {
        if (imported) return
        imported = true
        viewModelScope.launch {
            try {
                val outcome =
                    ImageImporter(repository)
                        .importFrom(listOf(uri), mode, nameOverride = nameOverride, tags = tags)
                _state.value =
                    _state.value.copy(
                        finished = true,
                        importedCount = outcome.importedIds.size,
                        duplicatesSkipped = outcome.duplicatesSkipped,
                        failedCount = outcome.failures.size,
                        storageFailure = outcome.failures.firstStorageFailureKind(),
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // IO-thread resume: only flip state here; the UI Toasts/finishes on Main.
                _state.value = _state.value.copy(finished = true, importFailed = true)
            }
        }
    }
}

private fun dateName(): String =
    java.text.SimpleDateFormat("yyyy-MM-dd HH-mm-ss", java.util.Locale.US).format(java.util.Date())

/** Typed getParcelableExtra needs API 33+ (minSdk is 31) — guard the older path. */
private fun Intent.streamExtra(): Uri? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(Intent.EXTRA_STREAM)
    }
