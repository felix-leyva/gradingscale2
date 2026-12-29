package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.ReadOnlyFileSystemException

/**
 * Java has no type for a full disk and its messages are translated, so the room which is left has to tell. [freeBytes]
 * null = nobody knows, as when the folder is gone.
 */
internal fun saveStopOf(error: Throwable, freeBytes: Long?, neededBytes: Long): ExportSaveStop = when {
    error is AccessDeniedException || error is ReadOnlyFileSystemException -> ExportSaveStop.NoPermission
    error is IOException && freeBytes != null && freeBytes < neededBytes -> ExportSaveStop.NoSpace
    else -> ExportSaveStop.Failed
}
