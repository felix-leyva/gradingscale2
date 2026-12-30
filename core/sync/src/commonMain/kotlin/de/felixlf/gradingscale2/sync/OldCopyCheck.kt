package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import io.github.aakira.napier.Napier

/**
 * Whether the data belongs to this installation, asked once per process and before any request (#117). It needs no sign-in: a
 * copied folder usually arrives signed out, and what is edited before the sign-in has to count as new.
 */
internal class OldCopyCheck(
    private val store: SyncStore,
    private val installationId: InstallationId,
    private val newDeviceId: () -> String,
) {
    private var isDone = false
    private var isReported = false

    /** False: nobody knows yet, so nothing may be sent; ask again later. After true the data is this installation's. */
    suspend fun pass(): Boolean {
        if (!isDone) isDone = check()
        return isDone
    }

    private suspend fun check(): Boolean {
        val installation = installationId.read().getOrElse {
            reportOnce()
            return false
        }
        return store.transaction { resetUnlessOf(installation) }.isSome()
    }

    /** Asked here and not before: a sign-out or a take-over can come while the id is read. */
    private suspend fun SyncTransaction.resetUnlessOf(installation: String) {
        val stored = state.read()
        if (stored.uid != null && stored.installationId != installation) beginOldCopy(newDeviceId(), installation)
    }

    /** A folder that can never be written would else fill the reports with every try. */
    private fun reportOnce() {
        if (!isReported) Napier.e { "The installation id cannot be read or stored: sync waits" }
        isReported = true
    }
}
