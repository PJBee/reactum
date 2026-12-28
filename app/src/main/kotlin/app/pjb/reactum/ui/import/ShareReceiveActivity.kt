package app.pjb.reactum.ui.import

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.import.ImageImporter
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.settingsDataStore
import app.pjb.reactum.ui.library.ImageEditorMode
import app.pjb.reactum.ui.library.ImageEditorSheet
import app.pjb.reactum.ui.theme.ReactumTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Share-receive entry (spec §9): SEND with an image MIME type → QUICK imports immediately
 * with a date-based name; REVIEW shows the unified editor sheet in CREATE mode first.
 * Finishes itself once resolved.
 */
class ShareReceiveActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Typed getParcelableExtra needs API 33+ (minSdk is 31) — guard the older path.
        val uri: Uri? =
            if (Build.VERSION.SDK_INT >= 33) {
                intent?.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent?.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        if (uri == null) {
            finish()
            return
        }
        val importer = ImageImporter(getKoin().get())
        val repository = getKoin().get<LibraryRepository>()
        lifecycleScope.launch {
            val settings = SettingsRepository(settingsDataStore).settings.first()
            when (settings.shareInMode) {
                ShareInMode.QUICK -> {
                    if (importSafely(importer, uri, ShareInMode.QUICK, dateName())) finish()
                }
                ShareInMode.REVIEW -> {
                    // Unified listing; the editor picker hides smart tags itself (decision 6).
                    val allTags = repository.observeAllTagsUnified().first()
                    setContent {
                        ReactumTheme(settings.theme, settings.wallpaperColors) {
                            ImageEditorSheet(
                                mode = ImageEditorMode.CREATE,
                                previewUri = uri,
                                initialName = "",
                                existingTags = allTags,
                                initialTags = emptySet(),
                                onConfirm = { name, tags ->
                                    lifecycleScope.launch {
                                        if (
                                            importSafely(
                                                importer,
                                                uri,
                                                ShareInMode.REVIEW,
                                                name.ifBlank { dateName() },
                                                tags,
                                            )
                                        ) {
                                            finish()
                                        }
                                    }
                                },
                                onDelete = null,
                                onDismiss = { finish() },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun dateName(): String = SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(Date())

    /**
     * Import with user-facing error handling (review fix): every failure mode (cap
     * rejection, dead URI — FileProvider throws IllegalArgumentException for
     * out-of-root paths — and I/O errors) Toasts + finishes instead of crashing the
     * share flow, hence the broad-catch suppression. CancellationException is
     * rethrown first: it is coroutine control flow, not an import failure. Returns
     * true when the import landed, so the caller only finishes on success (error
     * path finishes here).
     */
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private suspend fun importSafely(
        importer: ImageImporter,
        uri: Uri,
        mode: ShareInMode,
        nameOverride: String,
        tags: List<String> = emptyList(),
    ): Boolean =
        try {
            importer.importFrom(listOf(uri), mode, nameOverride = nameOverride, tags = tags)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toastImportFailed()
            finish()
            false
        }

    private fun toastImportFailed() {
        Toast.makeText(this, getString(R.string.import_failed), Toast.LENGTH_SHORT).show()
    }
}
