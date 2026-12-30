package app.pjb.reactum.data

import android.database.sqlite.SQLiteFullException
import android.system.ErrnoException
import android.system.OsConstants
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileNotFoundException
import java.io.IOException

/**
 * F-34 classifier: real framework exception types (instrumented, no Robolectric), deterministic
 * construction — no device disk-full simulation needed. Covers the typed ENOSPC signal, the
 * message fallback, the cause-chain walk, and the rule ordering that keeps a full disk from
 * being misread as a missing source.
 */
@RunWith(AndroidJUnit4::class)
class ImportFailureKindTest {
    @Test
    fun errnoEnospcIsStorageFull() {
        // What libcore throws when write() hits a full partition: ErrnoException, NOT IOException.
        assertEquals(
            ImportFailureKind.StorageFull,
            classifyImportFailure(ErrnoException("write failed: ENOSPC", OsConstants.ENOSPC)),
        )
    }

    @Test
    fun sqliteFullIsStorageFull() {
        assertEquals(
            ImportFailureKind.StorageFull,
            classifyImportFailure(SQLiteFullException("database or disk is full")),
        )
    }

    @Test
    fun noSpaceLeftMessageIsStorageFull() {
        assertEquals(
            ImportFailureKind.StorageFull,
            classifyImportFailure(IOException("No space left on device")),
        )
    }

    @Test
    fun fileNotFoundWithNoSpaceLeftMessageIsStorageFull() {
        // Ordering: a full disk can surface as a FileNotFoundException carrying the ENOSPC
        // message; the storage-full rules must win over the source-unavailable rule.
        assertEquals(
            ImportFailureKind.StorageFull,
            classifyImportFailure(FileNotFoundException("open failed: ENOSPC (No space left on device)")),
        )
    }

    @Test
    fun wrappedErrnoEnospcIsStorageFull() {
        // Framework paths rethrow ENOSPC wrapped (e.g. rethrowAsIOException) — the cause chain wins.
        val root = ErrnoException("write failed: ENOSPC", OsConstants.ENOSPC)
        assertEquals(
            ImportFailureKind.StorageFull,
            classifyImportFailure(IOException("copy failed", root)),
        )
    }

    @Test
    fun capRejectionIsRejected() {
        assertEquals(
            ImportFailureKind.Rejected,
            classifyImportFailure(ImportRejectedException("Import exceeds 16 bytes")),
        )
    }

    @Test
    fun bareFileNotFoundIsSourceUnavailable() {
        // Dead/denied source URI: not a storage problem, keeps the generic counted behaviour.
        assertEquals(
            ImportFailureKind.SourceUnavailable,
            classifyImportFailure(FileNotFoundException("No content provider found for: content://x/y/1")),
        )
    }

    @Test
    fun otherIoExceptionIsStorageIo() {
        assertEquals(
            ImportFailureKind.StorageIo,
            classifyImportFailure(IOException("I/O error")),
        )
    }

    @Test
    fun unrelatedThrowableIsOther() {
        assertEquals(
            ImportFailureKind.Other,
            classifyImportFailure(IllegalStateException("boom")),
        )
    }

    @Test
    fun firstStorageFailureKindPicksTheFirstStorageEntry() {
        val failures =
            listOf(
                ImportFailure("a", "dead", ImportFailureKind.SourceUnavailable),
                ImportFailure("b", "full", ImportFailureKind.StorageFull),
                ImportFailure("c", "io", ImportFailureKind.StorageIo),
            )
        assertEquals(ImportFailureKind.StorageFull, failures.firstStorageFailureKind())
        assertNull(listOf(ImportFailure("a", "dead")).firstStorageFailureKind())
        assertNull(emptyList<ImportFailure>().firstStorageFailureKind())
    }
}
