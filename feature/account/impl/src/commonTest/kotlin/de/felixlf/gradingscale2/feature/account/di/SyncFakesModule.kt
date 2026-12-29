package de.felixlf.gradingscale2.feature.account.di

import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import org.koin.dsl.module

internal fun syncFakesModule(notices: FakeSyncNotices = FakeSyncNotices()) = module {
    single<SyncNotices> { notices }
    single<SyncService> { FakeSyncService() }
}
