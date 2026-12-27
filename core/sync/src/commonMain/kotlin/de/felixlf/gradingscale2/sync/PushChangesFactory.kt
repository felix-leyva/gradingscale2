package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** For the account [uid] on the device [deviceId], the same two as those of [transport]. [newId] names a batch: unique for ever. */
fun pushChanges(
    uid: String,
    deviceId: String,
    store: SyncStore,
    transport: SyncTransport,
    newId: () -> String,
): PushChanges {
    val ownStore = OwnStore(uid, deviceId, store)
    val freezer = BatchFreezer(deviceId, ownStore, BatchBuilder(deviceId), newId)
    val unchangedRows = UnchangedRows(ownStore)
    val confirmer = BatchConfirmer(ownStore)
    return PushChangesImpl { PushRun(transport, ownStore, unchangedRows, freezer, confirmer) }
}
