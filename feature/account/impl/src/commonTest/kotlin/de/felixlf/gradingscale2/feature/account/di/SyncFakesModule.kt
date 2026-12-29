package de.felixlf.gradingscale2.feature.account.di

import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.setup.FakeSyncSetup
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import org.koin.dsl.module

internal fun syncFakesModule(notices: FakeSyncNotices = FakeSyncNotices()) = module {
    single<SyncNotices> { notices }
    single<SyncService> { FakeSyncService() }
    single<SyncSetup> { FakeSyncSetup() }
    single<SyncServer> {
        object : SyncServer {
            override val isConfigured = false

            override fun transport(uid: String, deviceId: String): SyncTransport = error("No screen here syncs")
        }
    }
}
