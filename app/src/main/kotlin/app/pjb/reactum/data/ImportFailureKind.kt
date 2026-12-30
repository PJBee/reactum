package app.pjb.reactum.data

import android.database.sqlite.SQLiteFullException
import android.system.ErrnoException
import android.system.OsConstants
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Why a single import entry failed, classified from the throwable the storage/DB layer
 * rethrew. The UI maps [StorageFull]/[StorageIo] to an actionable message; the remaining
 * kinds keep today's counted (generic) behaviour. The order of checks in
 * [classifyImportFailure] is deliberate: a full disk can surface as a [FileNotFoundException]
 * carrying the ENOSPC message, or wrap an [ErrnoException], so the storage-full rules run
 * before the source-unavailable and generic-IO rules.
 */
enum class ImportFailureKind {
    /** Disk/partition full (ENOSPC) or the DB hit its size limit — the user must free space. */
    StorageFull,

    /** A different I/O failure while writing (not full, not a missing source). */
    StorageIo,

    /** The source URI could not be opened (dead/denied) — not a storage problem. */
    SourceUnavailable,

    /** The image was rejected on purpose (byte/pixel cap). */
    Rejected,

    /** Anything else. */
    Other,
}

/**
 * Maps a rethrown import throwable to an [ImportFailureKind] by walking its cause chain, so a
 * failure wrapped by the framework (e.g. an [IOException] carrying an [ErrnoException]) is still
 * classified by its root cause.
 */
fun classifyImportFailure(throwable: Throwable): ImportFailureKind {
    val chain = generateSequence(throwable) { it.cause }
    return when {
        chain.any { it is SQLiteFullException } -> ImportFailureKind.StorageFull
        chain.any { it is ErrnoException && it.errno == OsConstants.ENOSPC } -> ImportFailureKind.StorageFull
        chain.any { it is IOException && it.message?.contains(NO_SPACE_LEFT, ignoreCase = true) == true } ->
            ImportFailureKind.StorageFull
        chain.any { it is ImportRejectedException } -> ImportFailureKind.Rejected
        chain.any { it is FileNotFoundException } -> ImportFailureKind.SourceUnavailable
        chain.any { it is IOException } -> ImportFailureKind.StorageIo
        else -> ImportFailureKind.Other
    }
}

/** The message libcore/bionic attach to ENOSPC failures; matched case-insensitively. */
private const val NO_SPACE_LEFT = "No space left on device"

/** First failure kind that maps to an actionable storage message, or null when no entry has one. */
fun List<ImportFailure>.firstStorageFailureKind(): ImportFailureKind? =
    firstOrNull { it.kind == ImportFailureKind.StorageFull || it.kind == ImportFailureKind.StorageIo }?.kind
