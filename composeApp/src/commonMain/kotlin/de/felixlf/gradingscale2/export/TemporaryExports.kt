package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Copies for a share sheet hold pupil names and must not stay. Those nobody took go at once. Those another app took cannot
 * be deleted when the sheet closes, because that app may still be reading. So they go before the next export and, for an
 * ended process, once at the start of the next one. One instance per process.
 */
internal class TemporaryExports(
    private val deleteAll: () -> Unit,
) {
    private val mutex = Mutex()
    private var mayHoldLeftovers = true

    /**
     * Does its work only on the first call of the process, and not after an export: the app calls it whenever its screens
     * appear, and copies of this process may be in use.
     */
    suspend fun deleteLeftoversOfEarlierProcess() = mutex.withLock {
        if (mayHoldLeftovers) deleteAll()
        mayHoldLeftovers = false
    }

    suspend fun <T> replaceAll(write: () -> T): T = mutex.withLock {
        mayHoldLeftovers = false
        deleteAll()
        write()
    }

    /** [stop] null = the file was taken. Else the sheet was cancelled or failed, or the file could not be written. */
    suspend fun deleteUnlessTaken(stop: ExportSaveStop?) {
        if (stop != null) mutex.withLock { deleteAll() }
    }
}
