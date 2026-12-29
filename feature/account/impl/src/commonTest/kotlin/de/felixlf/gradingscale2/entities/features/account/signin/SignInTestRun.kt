package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.signInModel(
    service: FakeAccountService,
    deletion: DeletionFakes = DeletionFakes(FakeAccountService()),
    canDeleteAccount: Boolean = false,
    notices: FakeSyncNotices = FakeSyncNotices(),
) = SignInUIModelImpl(
    scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
    accountService = service,
    deletionServer = deletion.server(isConfigured = canDeleteAccount),
    findUnfinishedDeletion = deletion.check,
    signOutUseCase = { service.signOut() },
    syncNotices = notices,
)

/** A model opened on [step], reached the way a user would. */
internal fun TestScope.modelAt(step: SignInStep, service: FakeAccountService = FakeAccountService()): SignInUIModelImpl {
    val command = when (step) {
        SignInStep.EmailSignIn -> SignInCommand.ContinueWithEmail
        SignInStep.CreateAccount -> SignInCommand.ShowCreateAccount
        SignInStep.ForgotPassword -> SignInCommand.ShowForgotPassword
        else -> error("Not reachable by one command: $step")
    }
    check(service.session.value == AccountSession.SignedOut)
    return signInModel(service).apply {
        sendCommand(command)
        sendCommand(SignInCommand.SetEmail("teacher@example.com"))
    }
}

internal fun SignInUIModel.finishedEvents(): Int = generateSequence { events.tryReceive().getOrNull() }.count()
