package app.pjb.reactum.ui.library

import app.pjb.reactum.data.ImportFailureKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Import feedback policy: one successful image is silent; summaries and failures stay visible. */
class LibraryImportFeedbackTest {
    @Test
    fun singleSuccessfulImportIsSilent() {
        assertTrue(ImportEvent.Imported(imported = 1, duplicates = 0, failed = 0).isSilentSingleImport)
    }

    @Test
    fun multiImageSuccessKeepsSummary() {
        assertFalse(ImportEvent.Imported(imported = 2, duplicates = 0, failed = 0).isSilentSingleImport)
    }

    @Test
    fun singleDuplicateKeepsSummary() {
        assertFalse(ImportEvent.Imported(imported = 0, duplicates = 1, failed = 0).isSilentSingleImport)
    }

    @Test
    fun singleFailureKeepsSummary() {
        assertFalse(ImportEvent.Imported(imported = 0, duplicates = 0, failed = 1).isSilentSingleImport)
    }

    @Test
    fun storageFailureIsNeverSilent() {
        assertFalse(
            ImportEvent
                .Imported(
                    imported = 1,
                    duplicates = 0,
                    failed = 0,
                    storageFailure = ImportFailureKind.StorageFull,
                ).isSilentSingleImport,
        )
        assertFalse(
            ImportEvent
                .Imported(
                    imported = 1,
                    duplicates = 0,
                    failed = 0,
                    storageFailure = ImportFailureKind.StorageIo,
                ).isSilentSingleImport,
        )
    }
}
