package app.pjb.reactum.ui.settings

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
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
            BackupExportDialogs(context, state)
            BackupRestoreDialogs(context, state, importer, scope)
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

/** Export progress + summary dialogs. */
@Composable
private fun BackupExportDialogs(
    context: Context,
    state: LibraryBackupState,
) {
    state.exportProgress?.let { progress ->
        BackupProgressDialog(
            title = stringResource(R.string.settings_export_title),
            progress = progress,
            onCancel = { state.exportJob?.cancel() },
        )
    }
    state.exportSummary?.let { summary ->
        BackupSummaryDialog(
            headline =
                context.getString(
                    R.string.export_result,
                    summary.exportedImages,
                    android.text.format.Formatter
                        .formatShortFileSize(context, summary.totalBytes),
                    summary.destinationName,
                ),
            failures = summary.failures.map { "${it.name}: ${it.reason}" },
            failedLabelRes = R.string.export_failed_entries,
            onDismiss = { state.exportSummary = null },
        )
    }
}

/** Import progress, summary, mode choice, and validation error dialogs. */
@Composable
private fun BackupRestoreDialogs(
    context: Context,
    state: LibraryBackupState,
    importer: LibraryBackupImporter,
    scope: CoroutineScope,
) {
    state.restoreProgress?.let { progress ->
        BackupProgressDialog(
            title = stringResource(R.string.settings_import_title),
            progress = progress,
            onCancel = { state.restoreJob?.cancel() },
        )
    }
    state.restoreSummary?.let { summary ->
        BackupSummaryDialog(
            headline =
                context.getString(
                    R.string.restore_result,
                    summary.imported,
                    summary.duplicatesSkipped,
                    summary.failures.size,
                ),
            failures = summary.failures.map { "${it.name}: ${it.reason}" },
            failedLabelRes = R.string.restore_failed_entries,
            onDismiss = { state.restoreSummary = null },
        )
    }
    state.restoreError?.let { message ->
        AlertDialog(
            onDismissRequest = { state.restoreError = null },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { state.restoreError = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
    val count = state.modeDialogImageCount
    val staged = state.pendingStaged
    if (count != null && staged != null) {
        val finish: (RestoreSummary) -> Unit = { summary ->
            state.restoreSummary = summary
            state.modeDialogImageCount = null
            state.pendingStaged = null
        }
        RestoreModeDialog(
            imageCount = count,
            onCancel = {
                state.modeDialogImageCount = null
                state.pendingStaged = null
                scope.launch { importer.discardStaging() }
            },
            onMerge = { scope.launch { finish(importer.restore(staged, RestoreMode.MERGE)) } },
            onReplace = { scope.launch { finish(importer.restore(staged, RestoreMode.REPLACE)) } },
        )
    }
}

/** Indeterminate-looking progress dialog with a Cancel action (cancels the job). */
@Composable
private fun BackupProgressDialog(
    title: String,
    progress: Float,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title)
                LinearProgressIndicator(progress = { progress })
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

/** Summary dialog: counts headline + failed entries list (name + short reason). */
@Composable
private fun BackupSummaryDialog(
    headline: String,
    failures: List<String>,
    failedLabelRes: Int,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(headline)
                if (failures.isNotEmpty()) {
                    Text(
                        stringResource(failedLabelRes, failures.size) + ": " + failures.joinToString("; "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        },
    )
}

/**
 * Cancel (default) / Merge / Replace, one dialog (agreed design #3). Replace states the
 * destruction explicitly; three actions exceed AlertDialog's two slots, so this is a Dialog
 * with the app's surfaceContainer card style.
 */
@Composable
private fun RestoreModeDialog(
    imageCount: Int,
    onCancel: () -> Unit,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(R.string.settings_import_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.restore_replace_confirm, imageCount))
                Button(
                    onClick = onMerge,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.restore_merge))
                }
                Button(
                    onClick = onReplace,
                    modifier = Modifier.fillMaxWidth(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                ) {
                    Text(stringResource(R.string.restore_replace))
                }
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        }
    }
}
