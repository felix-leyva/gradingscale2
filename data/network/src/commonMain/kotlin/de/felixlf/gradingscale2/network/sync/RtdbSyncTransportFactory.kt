package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** One client for all transports, so that switching accounts leaves none behind. */
private val syncHttpClient by lazy { provideSyncHttpClient() }

/**
 * The sync transport over the Realtime Database REST interface, for the account [uid] and the device [deviceId].
 * [databaseUrl] is the root of the database; query parameters in it (`?ns=` for the emulator) are kept.
 * Not bound in Koin yet: nothing collects it before #115, and only the desktop binds an [AccountService].
 */
fun rtdbSyncTransport(databaseUrl: String, uid: String, deviceId: String, accounts: AccountService): SyncTransport =
    RtdbSyncTransport(syncHttpClient, databaseUrl, uid, deviceId, accounts)
