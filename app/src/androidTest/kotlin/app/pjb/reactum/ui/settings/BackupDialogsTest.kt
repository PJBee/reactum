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
    fun restoreModeDialogOffersAllThreeActions() {
        val actions = mutableListOf<String>()
        rule.setContent {
            RestoreModeDialog(
                imageCount = 3,
                onCancel = { actions.add("cancel") },
                onMerge = { actions.add("merge") },
                onReplace = { actions.add("replace") },
            )
        }
        rule.onNode(hasTestTag("restore-mode-dialog")).assertExists()
        rule.onNodeWithText("Merge").performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Replace").performClick()
        assertTrue(actions == listOf("merge", "cancel", "replace"))
    }
}
