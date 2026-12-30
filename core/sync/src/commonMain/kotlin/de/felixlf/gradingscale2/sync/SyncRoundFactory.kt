package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * [SyncRound] for one account and device, with a push and a pull of its own: see [pushChanges] and [pullChanges] for the
 * parameters. [ownEntry] is the one of the process. [installationId] and [newDeviceId]: see [SyncParts].
 */
fun syncRound(
    uid: String,
    deviceId: String,
    store: SyncStore,
    transport: SyncTransport,
    accounts: AccountService,
    appVersion: String,
    onParked: ParkedRowReport,
    rubricArrivals: RubricArrivalReport,
    ownEntry: OwnDeviceEntry,
    installationId: InstallationId,
    newDeviceId: () -> String,
    newId: () -> String,
): SyncRound {
    val ownStore = OwnStore(uid, deviceId, store)
    val pull = pullChanges(uid, store, transport, appVersion, rubricArrivals, onParked)
    return SyncRoundImpl(
        transport = transport,
        unchangedRows = UnchangedRows(ownStore),
        push = pushChanges(uid, deviceId, store, transport, accounts, pull, newId),
        resyncStart = ResyncStart(ownStore),
        oldCopyReset = OldCopyReset(ownStore, installationId, newDeviceId),
        pull = PullAfterRefusal(pull, ownStore),
        devices = DeviceEntryKeeper(SyncPermit.Run(uid, deviceId), ownStore, transport, ownEntry),
        newReader = { ServerReader(uid, transport, accounts) },
    )
}
