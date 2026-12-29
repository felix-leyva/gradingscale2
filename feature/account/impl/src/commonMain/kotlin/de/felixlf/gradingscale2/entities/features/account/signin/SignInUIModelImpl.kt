package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.account.common.UnfinishedDeletionCheck
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The first step follows the session once; after that only the user's own actions move on, so a session that changes in
 * the background does not pull the form away. While a call runs, [SignInUIState.isBusy] stays true until everything that
 * belongs to it is done (creating an account includes its confirmation mail), and all commands are ignored, also typing:
 * the screen after a call names the address the call used. [SignInUIEvent.Finished] is queued before busy ends, so a
 * window that waits for the call can look for it then. Only [SignInCommand.Browser] is taken while busy.
 */
internal class SignInUIModelImpl(
    override val scope: CoroutineScope,
    private val accountService: AccountService,
    deletionServer: AccountDeletionServer,
    private val findUnfinishedDeletion: UnfinishedDeletionCheck,
    private val signOutUseCase: SignOutUseCase,
    syncNotices: SyncNotices,
) : SignInUIModel {
    override val events: Channel<SignInUIEvent> = Channel(Channel.BUFFERED)

    private val state = MutableStateFlow(
        SignInUIState(canUseGoogle = accountService.canSignInWithGoogle, canDeleteAccount = deletionServer.isConfigured),
    )
    override val uiState: StateFlow<SignInUIState> = state.asStateFlow()

    private var isFinished = false

    init {
        scope.launch { open(accountService.session.first { it != AccountSession.Restoring }) }
        scope.launch { accountService.browserSignIn.collect { waiting -> state.update { it.copy(browserCode = waiting?.code) } } }
        scope.launch { syncNotices.observe().collect { notices -> state.update { it.copy(hasSyncChanges = notices.isNotEmpty()) } } }
    }

    override fun sendCommand(command: SignInCommand) {
        if (command is SignInCommand.Browser) return onBrowser(command)
        val current = state.value
        if (current.isBusy || current.step == SignInStep.Loading || isFinished) return
        when (command) {
            is SignInCommand.SetEmail -> state.update { it.copy(email = command.email) }
            SignInCommand.ContinueWithEmail, SignInCommand.ShowSignIn -> show(SignInStep.EmailSignIn)
            SignInCommand.ContinueWithGoogle -> signInWithGoogle()
            SignInCommand.ShowProviders -> show(SignInStep.Providers)
            SignInCommand.ShowCreateAccount -> show(SignInStep.CreateAccount)
            SignInCommand.ShowForgotPassword -> show(SignInStep.ForgotPassword)
            is SignInCommand.SubmitSignIn -> signIn(command.password)
            is SignInCommand.SubmitCreateAccount -> createAccount(command.password)
            SignInCommand.SubmitPasswordReset -> sendPasswordReset()
            SignInCommand.ConfirmLinkOpened -> confirm()
            SignInCommand.ResendConfirmation -> resendConfirmation()
            SignInCommand.UseAnotherAddress -> useAnotherAddress()
            SignInCommand.DeleteAccount -> if (current.canDeleteAccount) openDeletion(current.step)
            SignInCommand.SignOut -> if (current.step == SignInStep.SignedIn) signOut()
            SignInCommand.ShowSyncChanges -> openSyncChanges(current)
            is SignInCommand.Browser -> Unit
        }
    }

    /** The port ignores both when nothing waits. */
    private fun onBrowser(command: SignInCommand.Browser) = when (command) {
        SignInCommand.OpenBrowserAgain -> accountService.openBrowserAgain()
        SignInCommand.CancelBrowserSignIn -> accountService.cancelBrowserSignIn()
    }

    private suspend fun open(session: AccountSession) {
        if (session is AccountSession.SignedIn && isHalfDeleted()) return finish(SignInUIEvent.DeleteAccount)
        when (val start = SignInStart.of(session)) {
            is SignInStart.Show -> state.update { it.copy(step = start.step, email = start.email) }
            SignInStart.Wait -> Unit
        }
    }

    /** An account in this state only waits for the rest: it can neither sync nor be used on. */
    private suspend fun isHalfDeleted(): Boolean = findUnfinishedDeletion() is UnfinishedDeletion.Account

    private fun openDeletion(step: SignInStep) {
        if (step == SignInStep.SignedIn || step is SignInStep.CheckInbox) work { finish(SignInUIEvent.DeleteAccount) }
    }

    private fun openSyncChanges(current: SignInUIState) {
        if (current.step == SignInStep.SignedIn && current.hasSyncChanges) work { finish(SignInUIEvent.ShowSyncChanges) }
    }

    /** Nothing may suspend before the call, or a browser blocks the pop-up. Errors stay here: this is where Google is. */
    private fun signInWithGoogle() = work {
        accountService.signInWithGoogle().fold(
            ifLeft = { error -> error.toSignInError()?.let(::reject) },
            ifRight = { enter(it) },
        )
    }

    private fun signIn(password: String) {
        val email = state.value.email.trim()
        when {
            email.isEmpty() -> reject(SignInError.MissingEmail)
            password.isEmpty() -> reject(SignInError.MissingPassword)
            else -> workWith(email) { accountService.signIn(email, password).orShowError { enter(it) } }
        }
    }

    private fun createAccount(password: String) {
        val email = state.value.email.trim()
        when {
            email.isEmpty() -> reject(SignInError.MissingEmail)
            password.isEmpty() -> reject(SignInError.MissingPassword)
            password.length < MIN_NEW_PASSWORD_LENGTH -> reject(SignInError.ShortPassword)
            else -> workWith(email) { accountService.createAccount(email, password).orShowError { continueWith(it) } }
        }
    }

    /** Not for a new account, which cannot have been deleted. */
    private suspend fun enter(account: Account) = if (isHalfDeleted()) finish(SignInUIEvent.DeleteAccount) else continueWith(account)

    private suspend fun continueWith(account: Account) {
        if (!account.needsConfirmation()) return finish()
        // The next screen names the address of the account, not what was typed.
        state.update { it.copy(email = account.email ?: it.email) }
        accountService.sendConfirmationEmail().fold(
            ifLeft = { error ->
                show(SignInStep.CheckInbox(ConfirmationMail.NotSent))
                showError(error)
            },
            ifRight = { show(SignInStep.CheckInbox(ConfirmationMail.Sent)) },
        )
    }

    private fun sendPasswordReset() {
        val email = state.value.email.trim()
        if (email.isEmpty()) return reject(SignInError.MissingEmail)
        workWith(email) { accountService.sendPasswordReset(email).orShowError { show(SignInStep.ResetSent) } }
    }

    private fun confirm() = work {
        accountService.reload().orShowError { account ->
            if (account.needsConfirmation()) state.update { it.copy(notice = SignInNotice.NotConfirmedYet) } else finish()
        }
    }

    private fun resendConfirmation() = work {
        accountService.sendConfirmationEmail().orShowError {
            state.update { it.copy(step = SignInStep.CheckInbox(ConfirmationMail.Sent), notice = SignInNotice.SentAgain) }
        }
    }

    private fun useAnotherAddress() = work {
        signOutUseCase().orShowError {
            state.update { it.copy(email = "") }
            show(SignInStep.CreateAccount)
        }
    }

    /** Every error stays here, also one that says the sign-in is over: the way on is to try again, not to sign in. */
    private fun signOut() = work {
        signOutUseCase().fold(ifLeft = { reject(SignInError.Account(it)) }, ifRight = { finish() })
    }

    private fun show(step: SignInStep) = state.update { it.copy(step = step, error = null, notice = null) }

    private fun reject(error: SignInError) = state.update { it.copy(error = error, notice = null) }

    private fun workWith(email: String, call: suspend () -> Unit) {
        state.update { it.copy(email = email) }
        work(call)
    }

    /** Busy is set before the coroutine starts, so a second tap in the same frame is already ignored. */
    private fun work(call: suspend () -> Unit) {
        state.update { it.copy(isBusy = true, error = null, notice = null) }
        scope.launch {
            try {
                call()
            } finally {
                state.update { it.copy(isBusy = false) }
            }
        }
    }

    private suspend fun <T> Either<AccountError, T>.orShowError(onSuccess: suspend (T) -> Unit) =
        fold(ifLeft = { showError(it) }, ifRight = { onSuccess(it) })

    /** A session that is gone cannot be confirmed or mailed: the only way on is to sign in again. */
    private fun showError(error: AccountError) {
        if (error == AccountError.SessionExpired || error == AccountError.NotSignedIn) show(SignInStep.EmailSignIn)
        state.update { it.copy(error = SignInError.Account(error)) }
    }

    private suspend fun finish(event: SignInUIEvent = SignInUIEvent.Finished) {
        isFinished = true
        events.send(event)
    }

    private companion object {
        /** The design asks for 8; the server alone would accept 6. */
        const val MIN_NEW_PASSWORD_LENGTH = 8
    }
}
