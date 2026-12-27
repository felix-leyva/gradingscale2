package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * For the account [uid] on the device [deviceId], the same two as those of [transport]. [accounts] is asked for a new token
 * after a refusal, and [pull] for the server's rows. [newId] names a batch: unique for ever.
 */
fun pushChanges(
    uid: String,
    deviceId: String,
    store: SyncStore,
    transport: SyncTransport,
    accounts: AccountService,
    pull: PullChanges,
    newId: () -> String,
): PushChanges {
    val ownStore = OwnStore(uid, deviceId, store)
    val freezer = BatchFreezer(deviceId, ownStore, BatchBuilder(deviceId), newId)
    val confirmer = BatchConfirmer(ownStore)
    val pullAfterRefusal = PullAfterRefusal(pull, ownStore)
    return PushChangesImpl {
        val server = ServerReader(uid, transport, accounts)
        val refusalCheck = RefusalCheck(server, ownStore)
        val giveUp = BatchGiveUp(deviceId, transport, server, ownStore, confirmer, refusalCheck)
        val sender = BatchSender(transport, server, ownStore, confirmer, refusalCheck, giveUp)
        PushRun(
            server = server,
            store = ownStore,
            unchangedRows = UnchangedRows(ownStore),
            confirmer = confirmer,
            sender = sender,
            batchGiveUp = giveUp,
            pull = pullAfterRefusal,
            sendLoop = SendLoop(server, freezer, sender, pullAfterRefusal, BlameStore(ownStore)),
        )
    }
}
