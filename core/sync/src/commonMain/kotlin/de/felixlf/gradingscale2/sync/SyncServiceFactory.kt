package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncService
import kotlinx.coroutines.CoroutineScope

/**
 * The one [SyncService] of the app. [scope] must live as long as the process, with a `SupervisorJob` and
 * `Dispatchers.Default`: in the scope of a screen, sync would end with the screen.
 */
fun syncService(parts: SyncParts, scope: CoroutineScope): SyncService {
    val ownEntry = OwnDeviceEntry(parts.ownDevice, parts.clock)
    return SyncServiceImpl(parts, scope, ownEntry) { permit -> accountLine(parts, permit, ownEntry) }
}

private fun accountLine(parts: SyncParts, permit: SyncPermit.Run, ownEntry: OwnDeviceEntry): AccountLine {
    val transport = parts.server.transport(permit.uid, permit.deviceId)
    val round = syncRound(
        uid = permit.uid,
        deviceId = permit.deviceId,
        store = parts.store,
        transport = transport,
        accounts = parts.accounts,
        appVersion = parts.appVersion,
        onParked = parts.onParked,
        rubricArrivals = parts.rubricArrivals,
        ownEntry = ownEntry,
        installationId = parts.installationId,
        newDeviceId = parts.newDeviceId,
        newId = parts.newId,
    )
    return AccountLine(round, transport.doorbell())
}
