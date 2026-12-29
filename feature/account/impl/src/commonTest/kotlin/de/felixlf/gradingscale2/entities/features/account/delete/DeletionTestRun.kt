package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.deletionModel(service: FakeAccountService, deletion: DeletionFakes): DeleteAccountUIModelImpl =
    deletionModel(CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)), service, deletion)

internal fun deletionModel(scope: CoroutineScope, service: FakeAccountService, deletion: DeletionFakes) = DeleteAccountUIModelImpl(
    scope = scope,
    accountService = service,
    offers = DeletionOffers(service, deletion.check, deletion.getOverview, deletion.signOut, deletion.accountShares),
    deleteAccount = deletion.delete,
    finishLocalDeletion = deletion.finishLocal,
    cancelDeletion = deletion.cancel,
    confirmAccountGone = deletion.confirmGone,
    signOut = deletion.signOut,
)

internal fun signedInWith(provider: AccountProvider = AccountProvider.Password, canSignInWithGoogle: Boolean = true) = FakeAccountService(
    AccountSession.SignedIn(testAccount(provider = provider), survivesRestart = true),
    canSignInWithGoogle = canSignInWithGoogle,
)

internal fun DeleteAccountUIModel.sentEvents() = generateSequence { events.tryReceive().getOrNull() }.toList()
