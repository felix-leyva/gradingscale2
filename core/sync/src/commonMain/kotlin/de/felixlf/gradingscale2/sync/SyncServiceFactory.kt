package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncService
import kotlinx.coroutines.CoroutineScope

/**
 * The one [SyncService] of the app. [scope] must live as long as the process, with a `SupervisorJob` and
 * `Dispatchers.Default`: in the scope of a screen, sync would end with the screen. Not to be started in the app before #113,
 * because it pulls.
 */
fun syncService(parts: SyncParts, scope: CoroutineScope): SyncService = SyncServiceImpl(parts, scope) { permit ->
    val transport = parts.server.transport(permit.uid, permit.deviceId)
    val round = syncRound(
        uid = permit.uid,
        deviceId = permit.deviceId,
        store = parts.store,
        transport = transport,
        accounts = parts.accounts,
        appVersion = parts.appVersion,
        onParked = parts.onParked,
        newId = parts.newId,
    )
    AccountLine(round, transport.doorbell())
}
