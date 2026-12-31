package app.pjb.reactum.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pjb.reactum.R

/** Replace card tint: a deeper error-container-family tint in both themes — the container
 *  token interpolated 10% toward the error token (`lerp(errorContainer, error, 0.1f)`;
 *  mockup light #FAC6BD vs base #FCD3CD). No outline/border: the tint alone separates it. */
private const val REPLACE_TINT_ERROR_FRACTION = 0.1f

/**
 * Import backup decision dialog (owner-approved redesign 2026-12-31): intro with both
 * counts, then two full-width option cards — Import (safe default, keeps the merge
 * behavior) and Replace (destructive, immediate) — each a single merged-semantics button
 * with title + supporting copy, and one dismissive Cancel at bottom-right. Three actions
 * exceed AlertDialog's two slots, so this stays a Dialog on the backup dialogs' shell.
 */
@Composable
internal fun RestoreModeDialog(
    backupImageCount: Int,
    libraryImageCount: Int,
    onCancel: () -> Unit,
    onImport: () -> Unit,
    onReplace: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BackupDialogScaffold(
        testTag = "restore-mode-dialog",
        title = stringResource(R.string.settings_import_title),
        icon = null, // iconless decision dialog: the option cards carry the imagery
        iconTint = scheme.primary,
        onDismiss = onCancel,
        confirm = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        },
    ) {
        Text(
            pluralStringResource(R.plurals.restore_intro_backup_count, backupImageCount, backupImageCount),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            pluralStringResource(R.plurals.restore_intro_library_count, libraryImageCount, libraryImageCount),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        RestoreModeCard(
            testTag = "restore-mode-import",
            icon = Icons.Outlined.LibraryAdd,
            title = stringResource(R.string.restore_import),
            description = stringResource(R.string.restore_import_supporting),
            containerColor = scheme.primaryContainer,
            accentColor = scheme.onPrimaryContainer,
            descriptionColor = scheme.onPrimaryContainer,
            onClick = onImport,
        )
        RestoreModeCard(
            testTag = "restore-mode-replace",
            icon = Icons.Filled.WarningAmber,
            title = stringResource(R.string.restore_replace),
            description = stringResource(R.string.restore_replace_supporting),
            containerColor = replaceCardTint(scheme),
            accentColor = scheme.onErrorContainer,
            descriptionColor = scheme.onPrimaryContainer,
            onClick = onReplace,
        )
    }
}

/** Replace card tint: [REPLACE_TINT_ERROR_FRACTION] of the way from error container to error. */
@Composable
private fun replaceCardTint(scheme: ColorScheme): Color =
    lerp(scheme.errorContainer, scheme.error, REPLACE_TINT_ERROR_FRACTION)

/** One option card: full-width 16dp-rounded tinted surface, stock icon + title on one line,
 *  supporting copy below. Merged semantics read it as a single labeled button. */
@Composable
private fun RestoreModeCard(
    testTag: String,
    icon: ImageVector,
    title: String,
    description: String,
    containerColor: Color,
    accentColor: Color,
    descriptionColor: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(containerColor)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) {
                    this.testTag = testTag
                    role = Role.Button
                }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = accentColor)
        }
        Text(description, style = MaterialTheme.typography.bodyMedium, color = descriptionColor)
    }
}
