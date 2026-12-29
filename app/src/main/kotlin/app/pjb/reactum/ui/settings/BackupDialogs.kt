package app.pjb.reactum.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.pjb.reactum.R
import app.pjb.reactum.data.backup.ExportSummary
import app.pjb.reactum.data.backup.LibraryBackupImporter
import app.pjb.reactum.data.backup.RestoreMode
import app.pjb.reactum.data.backup.RestoreSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Dialog container shape: the M3 dialog radius (28dp); the token shape scale has no
 *  dialog-level slot, and every backup dialog shares this one shape. */
private val BackupDialogShape = RoundedCornerShape(28.dp)

/** Badge icon size inside a dialog: larger than the 24dp inline default so the icon
 *  reads as the dialog's status mark. */
private val BackupDialogIconSize = 32.dp

/** Failure-list height cap: beyond this the list scrolls internally instead of
 *  growing the dialog past the screen. */
private val FailureListMaxHeight = 180.dp

/** Export progress + summary dialogs. */
@Composable
internal fun BackupExportDialogs(state: LibraryBackupState) {
    state.exportProgress?.let { progress ->
        BackupProgressDialog(
            title = stringResource(R.string.settings_export_title),
            progress = progress,
            onCancel = { state.exportJob?.cancel() },
        )
    }
    state.exportSummary?.let { summary ->
        ExportSummaryDialog(summary = summary, onDismiss = { state.exportSummary = null })
    }
}

/** Import progress, summary, mode choice, and validation error dialogs. */
@Composable
internal fun BackupRestoreDialogs(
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
        RestoreSummaryDialog(summary = summary, onDismiss = { state.restoreSummary = null })
    }
    state.restoreError?.let { message ->
        BackupErrorDialog(message = message, onDismiss = { state.restoreError = null })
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

/**
 * Shared shell for every backup dialog: the app's Dialog + Surface card (same container
 * shape/color as the rest of the app's elevated surfaces), status icon badge, centered
 * title, caller content, and a single prominent action. [confirm] carries the action
 * style so progress can offer an outlined Cancel while summaries offer a filled Done.
 */
@Composable
private fun BackupDialogScaffold(
    testTag: String,
    title: String,
    icon: ImageVector?,
    iconTint: Color,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = BackupDialogShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .semantics { this.testTag = testTag },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (icon != null) {
                    Icon(
                        icon,
                        contentDescription = null, // decorative: the title carries the meaning
                        tint = iconTint,
                        modifier = Modifier.size(BackupDialogIconSize),
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                content()
                confirm()
            }
        }
    }
}

/** Export summary: destination + size, failure list only when something failed. */
@Composable
internal fun ExportSummaryDialog(
    summary: ExportSummary,
    onDismiss: () -> Unit,
) {
    val size =
        android.text.format.Formatter
            .formatShortFileSize(LocalContext.current, summary.totalBytes)
    BackupDialogScaffold(
        testTag = "backup-summary-dialog",
        title = stringResource(R.string.export_summary_title),
        icon = Icons.Outlined.CheckCircle,
        iconTint = MaterialTheme.colorScheme.primary,
        onDismiss = onDismiss,
        confirm = { FilledDoneButton(onDismiss) },
    ) {
        Text(
            "${summary.destinationName} · $size",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        BackupFailureSection(
            failures = summary.failures.map { it.name to it.reason },
            labelRes = R.plurals.backup_export_failures,
        )
    }
}

/** Restore summary: three stat cells (imported / skipped / failed) + failure list. */
@Composable
internal fun RestoreSummaryDialog(
    summary: RestoreSummary,
    onDismiss: () -> Unit,
) {
    BackupDialogScaffold(
        testTag = "backup-summary-dialog",
        title = stringResource(R.string.restore_summary_title),
        icon = Icons.Outlined.CheckCircle,
        iconTint = MaterialTheme.colorScheme.primary,
        onDismiss = onDismiss,
        confirm = { FilledDoneButton(onDismiss) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            BackupStatCell(summary.imported, stringResource(R.string.backup_stat_imported))
            BackupStatCell(summary.duplicatesSkipped, stringResource(R.string.backup_stat_skipped))
            BackupStatCell(summary.failures.size, stringResource(R.string.backup_stat_failed))
        }
        BackupFailureSection(
            failures = summary.failures.map { it.name to it.reason },
            labelRes = R.plurals.backup_restore_failures,
        )
    }
}

/** One stat cell: emphasized number over a muted label. */
@Composable
private fun BackupStatCell(
    count: Int,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { this.testTag = "backup-stat" },
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Per-entry failure rows (name + reason), scrollable past [FailureListMaxHeight]. */
@Composable
private fun BackupFailureSection(
    failures: List<Pair<String, String>>,
    labelRes: Int,
) {
    if (failures.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            pluralStringResource(labelRes, failures.size, failures.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = FailureListMaxHeight)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            failures.forEach { (name, reason) ->
                Column(modifier = Modifier.semantics { this.testTag = "backup-failure-row" }) {
                    Text(name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The single prominent "Done" action shared by both summary dialogs. */
@Composable
private fun FilledDoneButton(onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.backup_done))
    }
}

/** Progress dialog: rounded determinate indicator + outlined Cancel. */
@Composable
internal fun BackupProgressDialog(
    title: String,
    progress: Float,
    onCancel: () -> Unit,
) {
    BackupDialogScaffold(
        testTag = "backup-progress-dialog",
        title = title,
        icon = null, // in-flight state: no status mark yet
        iconTint = MaterialTheme.colorScheme.primary,
        onDismiss = onCancel,
        confirm = {
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    ) {
        // M3 Expressive wavy progress: UNGATED in the resolved material3 1.5.0 artifact
        // (no @Experimental annotation, so no opt-in). The component enforces its own
        // fixed 240dp container width (LinearContainerWidth default), so no fillMaxWidth;
        // ProgressBarRangeInfo semantics and the Cancel action are unchanged.
        LinearWavyProgressIndicator(progress = { progress })
    }
}

/** Validation/failure error dialog: error-tinted mark, message, single OK. */
@Composable
private fun BackupErrorDialog(
    message: String,
    onDismiss: () -> Unit,
) {
    BackupDialogScaffold(
        testTag = "backup-error-dialog",
        title = stringResource(R.string.backup_error_title),
        icon = Icons.Outlined.Error,
        iconTint = MaterialTheme.colorScheme.error,
        onDismiss = onDismiss,
        confirm = {
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(android.R.string.ok))
            }
        },
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Cancel / Merge / Replace, one dialog (agreed design #3). Replace states the destruction
 * explicitly; three actions exceed AlertDialog's two slots, so this is a Dialog sharing
 * the backup dialogs' card shell. Hierarchy: Merge primary, Cancel neutral, Replace last
 * as the error-tonal destructive action.
 */
@Composable
internal fun RestoreModeDialog(
    imageCount: Int,
    onCancel: () -> Unit,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = BackupDialogShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .semantics { this.testTag = "restore-mode-dialog" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.settings_import_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    pluralStringResource(R.plurals.restore_replace_confirm, imageCount, imageCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onMerge, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.restore_merge))
                }
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(android.R.string.cancel))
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
            }
        }
    }
}
