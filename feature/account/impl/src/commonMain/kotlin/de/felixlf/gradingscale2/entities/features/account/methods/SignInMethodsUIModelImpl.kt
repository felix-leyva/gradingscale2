package de.felixlf.gradingscale2.entities.features.account.methods

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Adds and removes the ways to sign in. As in the sign-in window, all commands but the browser's are ignored while a call
 * runs, so the window can wait for it before it closes. A change the server refuses for want of a recent sign-in leads to
 * confirming it, and is then left to another tap: a browser opens Google's pop-up only from a click.
 */
internal class SignInMethodsUIModelImpl(
    override val scope: CoroutineScope,
    private val accountService: AccountService,
) : SignInMethodsUIModel {
    private val state = MutableStateFlow(
        SignInMethodsUIState(
            canSignInWithGoogle = accountService.canSignInWithGoogle,
            canAddGoogle = accountService.canAddGoogle,
        ),
    )
    override val uiState: StateFlow<SignInMethodsUIState> = state.asStateFlow()

    private var entry: SignInMethodsEntry? = null

    /** The account whose ways are shown; every change names it, so no other one is changed. */
    private var uid = ""

    init {
        scope.launch { accountService.browserSignIn.collect { waiting -> state.update { it.copy(browserCode = waiting?.code) } } }
    }

    override fun sendCommand(command: SignInMethodsCommand) {
        if (command is SignInMethodsCommand.Browser) return onBrowser(command)
        val current = state.value
        if (current.isBusy) return
        when (command) {
            is SignInMethodsCommand.Open -> if (entry == null) open(command.entry)
            SignInMethodsCommand.Retry -> if (current.step == SignInMethodsStep.Unreadable) load()
            SignInMethodsCommand.ShowAddPassword -> if (current.offersToAdd(AccountProvider.Password)) show(SignInMethodsStep.AddPassword)
            is SignInMethodsCommand.SubmitPassword -> if (current.step == SignInMethodsStep.AddPassword) addPassword(command.password)
            SignInMethodsCommand.AddGoogle -> if (current.offersToAdd(AccountProvider.Google)) addGoogle()
            is SignInMethodsCommand.AskRemoval -> askRemoval(command.provider)
            SignInMethodsCommand.Remove -> (current.step as? SignInMethodsStep.ConfirmRemoval)?.let { remove(it.provider) }
            SignInMethodsCommand.BackToList -> if (current.step.leadsBack()) show(SignInMethodsStep.List)
            is SignInMethodsCommand.ConfirmWithPassword -> confirmWithPassword(command.password)
            SignInMethodsCommand.ConfirmWithGoogle -> confirm(SignInProof.Google)
            is SignInMethodsCommand.Browser -> Unit
        }
    }

    /** The port ignores both when nothing waits. */
    private fun onBrowser(command: SignInMethodsCommand.Browser) = when (command) {
        SignInMethodsCommand.OpenBrowserAgain -> accountService.openBrowserAgain()
        SignInMethodsCommand.CancelBrowserSignIn -> accountService.cancelBrowserSignIn()
    }

    private fun SignInMethodsUIState.offersToAdd(provider: AccountProvider): Boolean =
        step == SignInMethodsStep.List && rows.any { it.provider == provider && it.canAdd }

    private fun SignInMethodsStep.leadsBack(): Boolean = this == SignInMethodsStep.AddPassword ||
        this == SignInMethodsStep.ConfirmSignIn || this is SignInMethodsStep.ConfirmRemoval

    private fun open(entry: SignInMethodsEntry) {
        this.entry = entry
        load()
    }

    private fun load() = work {
        show(SignInMethodsStep.Loading)
        val session = accountService.session.first { it != AccountSession.Restoring }
        if (session !is AccountSession.SignedIn) return@work unreadable(AccountError.NotSignedIn)
        uid = session.account.uid
        state.update { it.copy(address = session.account.email.orEmpty()) }
        accountService.signInMethods().fold(ifLeft = ::unreadable, ifRight = ::showLoaded)
    }

    private fun unreadable(error: AccountError) = state.update {
        it.copy(step = SignInMethodsStep.Unreadable, error = SignInMethodsError.Change(ChangeSignInError.Failed(error)))
    }

    private fun showLoaded(methods: ImmutableList<SignInMethod>) = state.update { current ->
        val loaded = current.copy(methods = methods, step = SignInMethodsStep.List, error = null)
        val canAdd = { provider: AccountProvider -> loaded.rows.any { it.provider == provider && it.canAdd } }
        when {
            entry == SignInMethodsEntry.AddPassword && canAdd(AccountProvider.Password) -> loaded.copy(step = SignInMethodsStep.AddPassword)
            entry == SignInMethodsEntry.AddGoogle && canAdd(AccountProvider.Google) -> loaded.copy(
                notice = SignInMethodsNotice.TapToAddGoogle,
            )
            else -> loaded
        }
    }

    private fun addPassword(password: String) = when {
        password.isEmpty() -> reject(SignInMethodsError.MissingPassword)
        password.length < MIN_NEW_PASSWORD_LENGTH -> reject(SignInMethodsError.ShortPassword)
        else -> work { accountService.addPassword(uid, password).apply() }
    }

    /** Nothing may suspend before the call, or a browser blocks the pop-up. */
    private fun addGoogle() = work { accountService.addGoogle(uid).apply() }

    private fun askRemoval(provider: AccountProvider) {
        val current = state.value
        val isRemovable = current.step == SignInMethodsStep.List && current.rows.any { it.provider == provider && it.canRemove }
        if (isRemovable) show(SignInMethodsStep.ConfirmRemoval(provider))
    }

    private fun remove(provider: AccountProvider) = work {
        accountService.removeSignInMethod(uid, provider).fold(
            ifLeft = { changeFailed(it) },
            ifRight = { left -> showAfterRemoval(provider, left) },
        )
    }

    /** Android answers with the old list when it cannot reload after the removal. */
    private suspend fun showAfterRemoval(removed: AccountProvider, left: ImmutableList<SignInMethod>) {
        if (left.none { it.provider == removed }) return showChanged(left)
        accountService.signInMethods().fold(ifLeft = ::unreadable, ifRight = ::showChanged)
    }

    private fun showChanged(methods: ImmutableList<SignInMethod>) =
        state.update { it.copy(methods = methods, step = SignInMethodsStep.List) }

    private suspend fun Either<ChangeSignInError, ImmutableList<SignInMethod>>.apply() =
        fold(ifLeft = { changeFailed(it) }, ifRight = ::showChanged)

    private suspend fun changeFailed(error: ChangeSignInError) {
        when (error) {
            ChangeSignInError.Cancelled -> Unit
            ChangeSignInError.NeedsFreshSignIn -> show(SignInMethodsStep.ConfirmSignIn)
            // The list on the screen is out of date: the other way is gone already.
            ChangeSignInError.LastMethod -> {
                accountService.signInMethods().onRight { methods -> state.update { it.copy(methods = methods) } }
                show(SignInMethodsStep.List)
                reject(SignInMethodsError.Change(error))
            }
            is ChangeSignInError.Failed -> failed(error)
            ChangeSignInError.PopupBlocked,
            ChangeSignInError.UsedByAnotherAccount,
            ChangeSignInError.EmailNotConfirmed,
            -> reject(SignInMethodsError.Change(error))
        }
    }

    /** The list of an account that is no longer signed in must not stay on the screen. */
    private fun failed(error: ChangeSignInError.Failed) {
        if (error.error != AccountError.NotSignedIn) return reject(SignInMethodsError.Change(error))
        state.update { it.copy(step = SignInMethodsStep.Unreadable, error = SignInMethodsError.AccountGone) }
    }

    private fun confirmWithPassword(password: String) {
        if (password.isEmpty()) return reject(SignInMethodsError.MissingPassword)
        confirm(SignInProof.Password(password))
    }

    /** Nothing may suspend before the call: see [addGoogle]. */
    private fun confirm(proof: SignInProof) {
        if (state.value.step != SignInMethodsStep.ConfirmSignIn) return
        work {
            accountService.confirmSignIn(proof).fold(
                ifLeft = { if (it != ConfirmSignInError.Cancelled) reject(SignInMethodsError.Confirm(it)) },
                ifRight = { state.update { it.copy(step = SignInMethodsStep.List, notice = SignInMethodsNotice.ConfirmedTryAgain) } },
            )
        }
    }

    private fun show(step: SignInMethodsStep) = state.update { it.copy(step = step, error = null, notice = null) }

    private fun reject(error: SignInMethodsError) = state.update { it.copy(error = error, notice = null) }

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

    private companion object {
        const val MIN_NEW_PASSWORD_LENGTH = 8
    }
}
