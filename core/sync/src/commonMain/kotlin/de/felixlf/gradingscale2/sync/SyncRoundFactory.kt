package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * [SyncRound] for one account and device, with a push and a pull of its own: see [pushChanges] and [pullChanges] for the
 * parameters. Not to be run in the app before #113, because it pulls.
 */
fun syncRound(
    uid: String,
    deviceId: String,
    store: SyncStore,
    transport: SyncTransport,
    accounts: AccountService,
    appVersion: String,
    onParked: ParkedRowReport,
    newId: () -> String,
): SyncRound {
    val ownStore = OwnStore(uid, deviceId, store)
    val pull = pullChanges(uid, store, transport, appVersion, onParked)
    return SyncRoundImpl(
        transport = transport,
        unchangedRows = UnchangedRows(ownStore),
        push = pushChanges(uid, deviceId, store, transport, accounts, pull, newId),
        pull = PullAfterRefusal(pull, ownStore),
        newReader = { ServerReader(uid, transport, accounts) },
    )
}
