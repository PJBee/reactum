package app.pjb.reactum.ui.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pjb.reactum.data.backup.ExportFailure
import app.pjb.reactum.data.backup.ExportSummary
import app.pjb.reactum.data.backup.RestoreFailure
import app.pjb.reactum.data.backup.RestoreMode
import app.pjb.reactum.data.backup.RestoreSummary
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Backup dialog surfaces: the redesigned summary/progress/mode dialogs render their
 * testTags, stats, and failure rows, and their actions invoke the dismiss/confirm
 * callbacks. Composed directly (no SAF flow needed), so the assertions are about the
 * dialog contract, not screenshots.
 */
@RunWith(AndroidJUnit4::class)
class BackupDialogsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun exportSummaryShowsDestinationStatsAndDismisses() {
        var dismissed = false
        rule.setContent {
            ExportSummaryDialog(
                summary =
                    ExportSummary(
                        exportedImages = 10,
                        totalBytes = 12_300_000,
                        destinationName = "reactum-backup-2026-12-29.zip",
                        failures = listOf(ExportFailure("cat.png", "unreadable")),
                    ),
                onDismiss = { dismissed = true },
            )
        }
        rule.onNode(hasTestTag("backup-summary-dialog")).assertExists()
        rule.onNodeWithText("Backup complete").assertExists()
        // substring = true is explicit: the resolved compose ui-test defaults substring to
        // false, and the destination renders inside "name · size" text.
        rule.onNodeWithText("reactum-backup-2026-12-29.zip", substring = true).assertExists()
        // Failure list: one tagged row carrying name + reason, never a joined blob.
        rule.onAllNodes(hasTestTag("backup-failure-row")).assertCountEquals(1)
        rule.onNodeWithText("unreadable").assertExists()
        rule.onNodeWithText("Done").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun restoreSummaryShowsThreeStatCellsAndNoFailuresWhenClean() {
        var dismissed = false
        rule.setContent {
            RestoreSummaryDialog(
                summary =
                    RestoreSummary(
                        mode = RestoreMode.MERGE,
                        imported = 7,
                        duplicatesSkipped = 2,
                        failures = emptyList(),
                    ),
                onDismiss = { dismissed = true },
            )
        }
        rule.onNode(hasTestTag("backup-summary-dialog")).assertExists()
        rule.onNodeWithText("Restore complete").assertExists()
        rule.onAllNodes(hasTestTag("backup-stat")).assertCountEquals(3)
        rule.onNodeWithText("7").assertExists()
        rule.onNodeWithText("Imported").assertExists()
        rule.onNodeWithText("Skipped").assertExists()
        rule.onNodeWithText("Failed").assertExists()
        // Clean restore: no failure section.
        rule.onAllNodes(hasTestTag("backup-failure-row")).assertCountEquals(0)
        rule.onNodeWithText("Done").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun restoreFailureRowsShowPerEntryReasons() {
        rule.setContent {
            RestoreSummaryDialog(
                summary =
                    RestoreSummary(
                        mode = RestoreMode.REPLACE,
                        imported = 0,
                        duplicatesSkipped = 0,
                        failures =
                            listOf(
                                RestoreFailure("a.png", "corrupt"),
                                RestoreFailure("b.png", "missing tag"),
                            ),
                    ),
                onDismiss = {},
            )
        }
        rule.onAllNodes(hasTestTag("backup-failure-row")).assertCountEquals(2)
        rule.onNodeWithText("corrupt").assertExists()
        rule.onNodeWithText("missing tag").assertExists()
    }

    @Test
    fun progressDialogCancels() {
        var cancelled = false
        rule.setContent {
            BackupProgressDialog(
                title = "Export library",
                progress = 0.5f,
                onCancel = { cancelled = true },
            )
        }
        rule.onNode(hasTestTag("backup-progress-dialog")).assertExists()
        rule.onNodeWithText("Export library").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun restoreModeDialogShowsBothCountsAndOffersImportReplaceCancel() {
        val actions = mutableListOf<String>()
        rule.setContent {
            RestoreModeDialog(
                backupImageCount = 3,
                libraryImageCount = 12,
                onCancel = { actions.add("cancel") },
                onImport = { actions.add("import") },
                onReplace = { actions.add("replace") },
            )
        }
        rule.onNode(hasTestTag("restore-mode-dialog")).assertExists()
        // Intro carries both counts, pluralized independently.
        rule.onNodeWithText("This backup has 3 images.").assertExists()
        rule.onNodeWithText("Your library has 12 images.").assertExists()
        // Option cards are single merged buttons with their supporting copy.
        rule.onNode(hasTestTag("restore-mode-import")).assertExists()
        rule
            .onNodeWithText(
                "Keep your current library and settings. Adds new images and tags from the backup; duplicate images are skipped.",
            ).assertExists()
        rule.onNode(hasTestTag("restore-mode-replace")).assertExists()
        rule.onNodeWithText("Delete all images, tags, and settings and replace them with the backup.").assertExists()
        rule.onNodeWithText("Import").performClick()
        rule.onNodeWithText("Replace").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertTrue(actions == listOf("import", "replace", "cancel"))
    }

    @Test
    fun restoreModeDialogIntroIsSingularAware() {
        rule.setContent {
            RestoreModeDialog(
                backupImageCount = 1,
                libraryImageCount = 1,
                onCancel = {},
                onImport = {},
                onReplace = {},
            )
        }
        rule.onNodeWithText("This backup has 1 image.").assertExists()
        rule.onNodeWithText("Your library has 1 image.").assertExists()
    }
}
