package de.felixlf.gradingscale2.features.account

import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.delete.deletionModel
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.panel.FakeAccountDevices
import de.felixlf.gradingscale2.entities.features.account.panel.PanelLookups
import de.felixlf.gradingscale2.entities.features.account.panel.SignOutOffer
import de.felixlf.gradingscale2.entities.features.account.setup.FakeSyncSetup
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModelImpl
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountViewModel
import de.felixlf.gradingscale2.features.account.panel.AccountPanelViewModel
import de.felixlf.gradingscale2.features.account.setup.FirstSyncViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.time.Clock

private fun uiScope() = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())

internal fun signInViewModel(
    service: FakeAccountService,
    deletion: DeletionFakes = DeletionFakes(service, calls = mutableListOf()),
    sync: FakeSyncService = FakeSyncService(),
) = SignInViewModel(
    SignInUIModelImpl(uiScope(), service, deletion.server(isConfigured = true), deletion.check, deletion.signOut, sync),
)

internal fun panelViewModel(
    service: FakeAccountService,
    deletion: DeletionFakes = DeletionFakes(service, calls = mutableListOf()),
    sync: FakeSyncService = FakeSyncService(),
    setup: SyncSetupState = SyncSetupState.Done,
    signOut: SignOutOfDeviceUseCase = SignOutOfDeviceUseCase {
        service.signOut().map { SignOutResult.Done }.mapLeft(SignOutProblem::NotSignedOut)
    },
) = AccountPanelViewModel(
    AccountPanelUIModelImpl(
        scope = uiScope(),
        accountService = service,
        deletionServer = deletion.server(isConfigured = true),
        deletionDao = FakeAccountDeletionDao(),
        localData = FakeLocalDataDao(),
        sync = sync,
        setup = FakeSyncSetup().apply { state.value = setup },
        notices = FakeSyncNotices(),
        devices = FakeAccountDevices(),
        lookups = PanelLookups(service, deletion.accountShares, deletion.check),
        signOutOffer = SignOutOffer(
            getOverview = { Some(DeletionFakes.overviewOf(LocalDataOwner.ThisAccount)) },
            deletionDao = FakeAccountDeletionDao(),
            localData = FakeLocalDataDao(),
        ),
        signOutOfDevice = signOut,
        askWhetherAccountIsGone = { LoginState.Unclear },
        clock = Clock.System,
    ),
)

internal fun deleteAccountViewModel(service: FakeAccountService, deletion: DeletionFakes) =
    DeleteAccountViewModel(deletionModel(uiScope(), service, deletion))

/** Signing out fails: what it shows must not end the session. */
internal fun firstSyncViewModel(setup: FakeSyncSetup) = FirstSyncViewModel(
    FirstSyncUIModelImpl(uiScope(), setup, FakeSyncService(), SignOutUseCase { error("Stays in") }, Clock.System),
)
