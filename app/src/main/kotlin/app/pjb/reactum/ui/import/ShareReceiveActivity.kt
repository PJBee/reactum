package app.pjb.reactum.ui.import

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.pjb.reactum.R
import app.pjb.reactum.data.ImportFailureKind
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ShareInMode
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.ui.library.ImageEditorMode
import app.pjb.reactum.ui.library.ImageEditorSheet
import app.pjb.reactum.ui.theme.ReactumTheme
import app.pjb.reactum.ui.theme.applyReactumThemeAppearance
import app.pjb.reactum.ui.theme.resolveDark
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin

/**
 * Share-receive entry (spec §9): SEND with an image MIME type → QUICK imports immediately
 * with a date-based name; REVIEW shows the unified editor sheet in CREATE mode first.
 * Finishes itself once resolved. The pending URI/settings/tags and import resolution
 * live in [ShareReceiveViewModel], so rotation re-enters the same sheet instead of
 * restarting an async read or dropping the sheet state.
 */
class ShareReceiveActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val koin = getKoin()
        val viewModel: ShareReceiveViewModel =
            ViewModelProvider(
                this,
                object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        ShareReceiveViewModel(
                            koin.get<SettingsRepository>(),
                            koin.get<LibraryRepository>(),
                        ) as T
                },
            )[ShareReceiveViewModel::class.java]
        viewModel.onIntent(intent)
        // Finish/Toast live in a lifecycle collector, not a composable effect:
        // import resolution must not wait on a recomposition to take effect.
        var toastShown = false
        lifecycleScope.launch {
            viewModel.state.collectLatest { state ->
                // Set bars as soon as settings load — don't wait on a themed
                // recomposition (the SideEffect in ReactumTheme covers the rest).
                if (state.ready) applyStatusAppearance(state.theme)
                // QUICK (and error paths) finish immediately with a counts toast; REVIEW
                // finished state is handled in composition: result snackbar, then finish.
                val reviewPending = state.finished && state.shareInMode == ShareInMode.REVIEW
                if (state.invalid || (state.finished && !reviewPending)) {
                    if (state.finished && !toastShown) {
                        toastShown = true
                        // Storage-classified failures get the actionable message; otherwise the
                        // counts Toast covers every outcome: imported, duplicate-skipped, failed.
                        val text =
                            when (state.storageFailure) {
                                ImportFailureKind.StorageFull -> getString(R.string.import_storage_full)
                                ImportFailureKind.StorageIo -> getString(R.string.import_storage_io)
                                else ->
                                    if (state.importFailed) {
                                        getString(R.string.import_failed)
                                    } else {
                                        getString(
                                            R.string.share_quick_result,
                                            state.importedCount,
                                            state.duplicatesSkipped,
                                            state.failedCount,
                                        )
                                    }
                            }
                        Toast
                            .makeText(this@ShareReceiveActivity, text, Toast.LENGTH_SHORT)
                            .show()
                    }
                    finish()
                }
            }
        }
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Gate the theme on the loaded settings (as the pre-ViewModel code did)
            // so the first themed frame already uses the user's theme.
            if (state.ready) {
                ReactumTheme(themeMode = state.theme, wallpaperColors = state.wallpaperColors) {
                    val snackbarHostState = remember { SnackbarHostState() }
                    ReviewResultEffect(state, snackbarHostState) { finish() }
                    // Box host (not Scaffold): the sheet content manages its own insets,
                    // and Scaffold would demand an unused padding parameter.
                    Box {
                        ShareReceiveContent(viewModel = viewModel, state = state)
                        SnackbarHost(
                            snackbarHostState,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}

/** Status-bar appearance follows the saved theme as soon as settings load. */
private fun ShareReceiveActivity.applyStatusAppearance(theme: ThemeMode) {
    val systemDark =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    window.insetsController?.applyReactumThemeAppearance(theme.resolveDark(systemDark))
}

/**
 * REVIEW shows the counts snackbar, then finishes (design #5); QUICK never reaches a
 * finished state in composition (the activity collector already finished it).
 */
@Composable
private fun ReviewResultEffect(
    state: ShareReceiveUiState,
    snackbarHostState: SnackbarHostState,
    onFinished: () -> Unit,
) {
    val text =
        when (state.storageFailure) {
            ImportFailureKind.StorageFull -> stringResource(R.string.import_storage_full)
            ImportFailureKind.StorageIo -> stringResource(R.string.import_storage_io)
            else ->
                if (state.importFailed) {
                    stringResource(R.string.import_failed)
                } else {
                    stringResource(
                        R.string.import_result,
                        state.importedCount,
                        state.duplicatesSkipped,
                        state.failedCount,
                    )
                }
        }
    LaunchedEffect(state.finished, state.shareInMode) {
        if (state.finished && state.shareInMode == ShareInMode.REVIEW) {
            snackbarHostState.showSnackbar(text)
            onFinished()
        }
    }
}

@Composable
private fun ShareReceiveContent(
    viewModel: ShareReceiveViewModel,
    state: ShareReceiveUiState,
) {
    val context = LocalContext.current
    val activity = context as Activity

    if (state.finished) return
    val uri = state.uri ?: return

    when (state.shareInMode) {
        ShareInMode.QUICK ->
            // Import is in flight in the ViewModel; show nothing until it resolves.
            Unit
        ShareInMode.REVIEW ->
            ImageEditorSheet(
                mode = ImageEditorMode.CREATE,
                previewUri = uri,
                initialName = "",
                existingTags = state.tags,
                initialTags = emptySet(),
                onConfirm = { name, tags -> viewModel.confirmReview(name, tags) },
                onDelete = null,
                onDismiss = { activity.finish() },
            )
    }
}
