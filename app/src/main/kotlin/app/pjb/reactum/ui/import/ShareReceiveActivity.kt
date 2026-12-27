package app.pjb.reactum.ui.import

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.import.ImageImporter
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.settingsDataStore
import app.pjb.reactum.ui.library.ImageEditorMode
import app.pjb.reactum.ui.library.ImageEditorSheet
import app.pjb.reactum.ui.theme.ReactumTheme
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
                    importer.importFrom(listOf(uri), ShareInMode.QUICK, nameOverride = dateName())
                    finish()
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
                                        importer.importFrom(
                                            listOf(uri),
                                            ShareInMode.REVIEW,
                                            nameOverride = name.ifBlank { dateName() },
                                            tags = tags,
                                        )
                                        finish()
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
}
