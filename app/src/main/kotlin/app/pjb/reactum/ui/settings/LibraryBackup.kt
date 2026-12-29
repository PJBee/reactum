package app.pjb.reactum.ui.settings

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.pjb.reactum.R
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.backup.BackupRejectedException
import app.pjb.reactum.data.backup.BackupRejection
import app.pjb.reactum.data.backup.ExportSummary
import app.pjb.reactum.data.backup.LibraryBackupImporter
import app.pjb.reactum.data.backup.LibraryExporter
import app.pjb.reactum.data.backup.RestoreMode
import app.pjb.reactum.data.backup.RestoreSummary
import app.pjb.reactum.data.backup.StagedBackup
import app.pjb.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.getKoin
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Suggested backup file name: reactum-backup-YYYY-MM-DD.zip (agreed design #1). */
internal fun suggestedBackupName(now: Date = Date()): String =
    "reactum-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now) + ".zip"

/** Rows call into this; [dialogs] renders progress/summary/mode/error dialogs. */
internal class LibraryBackupCallbacks internal constructor(
    val onExportClick: () -> Unit,
    val onImportClick: () -> Unit,
    val dialogs: @Composable () -> Unit,
)

/** Mutable UI state for the backup flows, read by [BackupDialogs]. */
internal class LibraryBackupState {
    var exportProgress by mutableStateOf<Float?>(null)
    var exportSummary by mutableStateOf<ExportSummary?>(null)
    var exportJob by mutableStateOf<Job?>(null)
    var restoreProgress by mutableStateOf<Float?>(null)
    var restoreSummary by mutableStateOf<RestoreSummary?>(null)
    var restoreError by mutableStateOf<String?>(null)
    var modeDialogImageCount by mutableStateOf<Int?>(null)
    var pendingStaged by mutableStateOf<StagedBackup?>(null)
    var restoreJob by mutableStateOf<Job?>(null)
}

/**
 * Library backup coordinator for the Settings rows: SAF launchers (export CreateDocument with
 * a date-suggested name, import OpenDocument accepting zip/octet-stream), a cancelable progress
 * dialog, the Cancel/Merge/Replace mode dialog, and summary dialogs. Validation always runs
 * before any library write (agreed design #3).
 */
@Composable
internal fun rememberLibraryBackup(activity: Activity): LibraryBackupCallbacks {
    val context = LocalContext.current
    val koin = activity.getKoin()
    val repository = koin.get<LibraryRepository>()
    val exporter = koin.get<LibraryExporter>()
    val importer =
        remember(activity) {
            LibraryBackupImporter(activity, repository, koin.get<SettingsRepository>(), koin.get())
        }
    val scope = rememberCoroutineScope()
    val state = remember { LibraryBackupState() }

    val launchExport = rememberExportLauncher(context, scope, exporter, state)
    val launchImport = rememberImportLauncher(context, scope, repository, importer, state)

    return LibraryBackupCallbacks(
        onExportClick = { launchExport(suggestedBackupName()) },
        onImportClick = { launchImport() },
        dialogs = {
            BackupExportDialogs(state)
            BackupRestoreDialogs(state, importer, scope)
        },
    )
}

/** Export launcher: SAF CreateDocument, then export to a temp file + copy with cancel cleanup. */
@Composable
@Suppress("TooGenericExceptionCaught", "SwallowedException") // cancel/failure boundaries must not crash the UI
private fun rememberExportLauncher(
    context: Context,
    scope: CoroutineScope,
    exporter: LibraryExporter,
    state: LibraryBackupState,
): (String) -> Unit {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            state.exportJob =
                scope.launch {
                    state.exportProgress = 0f
                    try {
                        state.exportSummary = exporter.export(uri) { state.exportProgress = it }
                    } catch (e: CancellationException) {
                        // Cancel button: the exporter already purged temp + partial destination.
                    } catch (e: Exception) {
                        state.restoreError = e.message ?: context.getString(R.string.import_invalid_backup)
                    } finally {
                        state.exportProgress = null
                    }
                }
        }
    return { name -> launcher.launch(name) }
}

/** Import launcher: SAF OpenDocument, validate into staging, then mode dialog or direct restore. */
@Composable
@Suppress("TooGenericExceptionCaught", "SwallowedException") // cancel/reject boundaries must not crash the UI
private fun rememberImportLauncher(
    context: Context,
    scope: CoroutineScope,
    repository: LibraryRepository,
    importer: LibraryBackupImporter,
    state: LibraryBackupState,
): () -> Unit {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            state.restoreJob =
                scope.launch {
                    state.restoreProgress = 0f
                    try {
                        val staged = importer.validate(uri) { state.restoreProgress = it }
                        val count = repository.observeLibrary().first().size
                        if (count == 0) {
                            state.restoreSummary = importer.restore(staged, RestoreMode.REPLACE)
                        } else {
                            state.pendingStaged = staged
                            state.modeDialogImageCount = count
                        }
                    } catch (e: CancellationException) {
                        importer.discardStaging()
                    } catch (e: BackupRejectedException) {
                        importer.discardStaging()
                        state.restoreError =
                            if (e.rejection == BackupRejection.NEWER_FORMAT) {
                                context.getString(R.string.import_newer_format)
                            } else {
                                context.getString(R.string.import_invalid_backup)
                            }
                    } finally {
                        state.restoreProgress = null
                    }
                }
        }
    return { launcher.launch(arrayOf("application/zip", "application/octet-stream")) }
}
