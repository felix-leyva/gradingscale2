package de.felixlf.gradingscale2.features.account

import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.delete.deletionModel
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModelImpl
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private fun uiScope() = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())

internal fun signInViewModel(
    service: FakeAccountService,
    deletion: DeletionFakes = DeletionFakes(service, calls = mutableListOf()),
    notices: FakeSyncNotices = FakeSyncNotices(),
) = SignInViewModel(
    SignInUIModelImpl(uiScope(), service, deletion.server(isConfigured = true), deletion.check, deletion.signOut, notices),
)

internal fun deleteAccountViewModel(service: FakeAccountService, deletion: DeletionFakes) =
    DeleteAccountViewModel(deletionModel(uiScope(), service, deletion))
