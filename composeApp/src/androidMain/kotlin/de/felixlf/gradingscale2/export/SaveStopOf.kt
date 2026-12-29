package de.felixlf.gradingscale2.export

import android.system.ErrnoException
import android.system.OsConstants
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop

/** The cause is often wrapped, and the messages are for logs, which must not see them. */
internal fun saveStopOf(error: Throwable): ExportSaveStop =
    generateSequence(error) { it.cause }.take(MAX_CAUSES).firstNotNullOfOrNull(::knownStopOf) ?: ExportSaveStop.Failed

private fun knownStopOf(cause: Throwable): ExportSaveStop? = when (cause) {
    is SecurityException -> ExportSaveStop.NoPermission
    is ErrnoException -> when (cause.errno) {
        OsConstants.ENOSPC, OsConstants.EDQUOT -> ExportSaveStop.NoSpace
        OsConstants.EACCES, OsConstants.EPERM, OsConstants.EROFS -> ExportSaveStop.NoPermission
        else -> null
    }
    else -> null
}

/** Causes can form a circle. */
private const val MAX_CAUSES = 10
