package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck

/** Makes a new device of a copy that only the ack gave away, because the installation id was copied too (#117). */
internal class OldCopyReset(
    private val store: OwnStore,
    private val installationId: InstallationId,
    private val newDeviceId: () -> String,
) {
    /**
     * Does nothing if [ack] is no proof any more ([AckVerdict]), or if the installation id cannot be read now: then the next round
     * finds the same ack. The new device id ends the worker of this one.
     */
    suspend fun begin(ack: SyncAck) {
        val installation = installationId.read().getOrElse { return }
        store.transaction { state ->
            if (AckVerdict.isStillOldCopy(ack, outbox.batch(), state.nextSeq)) beginOldCopy(newDeviceId(), installation)
        }
    }
}
