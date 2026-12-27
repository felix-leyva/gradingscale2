package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.BuildBaseUrls
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.network.sync.RtdbSyncServer
import de.felixlf.gradingscale2.network.sync.rtdbSyncTransport

/** Says only where the server is. Whether this build may sync at all is asked where the sync service is made (#115). */
internal fun provideSyncServer(accounts: AccountService): SyncServer = syncServerOf(BuildBaseUrls.SHARED_URL, accounts)

internal fun syncServerOf(sharedUrl: String, accounts: AccountService): SyncServer =
    RtdbSyncServer(sharedUrl) { databaseUrl, uid, deviceId -> rtdbSyncTransport(databaseUrl, uid, deviceId, accounts) }
