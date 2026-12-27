package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** One client for all transports and for deleting an account, so that switching accounts leaves none behind. */
internal val syncHttpClient by lazy { provideSyncHttpClient() }

/**
 * The sync transport over the Realtime Database REST interface, for the account [uid] and the device [deviceId].
 * [databaseUrl] is the root of the database; query parameters in it (`?ns=` for the emulator) are kept.
 * The app gets it from its `SyncServer`; it is never bound in Koin, because there is one for each account and device.
 */
fun rtdbSyncTransport(databaseUrl: String, uid: String, deviceId: String, accounts: AccountService): SyncTransport =
    RtdbSyncTransport(syncHttpClient, databaseUrl, uid, deviceId, accounts)
