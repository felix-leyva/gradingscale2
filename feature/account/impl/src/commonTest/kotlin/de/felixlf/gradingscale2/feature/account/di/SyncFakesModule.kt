package de.felixlf.gradingscale2.feature.account.di

import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.panel.FakeAccountDevices
import de.felixlf.gradingscale2.entities.features.account.setup.FakeSyncSetup
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.HasOnlyUntouchedExampleUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module

internal fun syncFakesModule(notices: FakeSyncNotices = FakeSyncNotices()) = module {
    single<SyncNotices> { notices }
    single<SyncService> { FakeSyncService() }
    single<SyncSetup> { FakeSyncSetup() }
    single<AccountDevices> { FakeAccountDevices() }
    single<GetSyncWordUseCase> { GetSyncWordUseCase { flowOf(SyncWord.Unsaid) } }
    single<ShowSnackbarUseCase> { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
    single<HasOnlyUntouchedExampleUseCase> { HasOnlyUntouchedExampleUseCase { false } }
    single<SyncServer> {
        object : SyncServer {
            override val isConfigured = false

            override fun transport(uid: String, deviceId: String): SyncTransport = error("No screen here syncs")
        }
    }
}
