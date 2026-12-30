package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCase
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * While a call runs, [DeleteAccountUIState.isBusy] stays true until its answer is on screen, and all commands but
 * [DeleteAccountCommand.DuringCall] are ignored, so a second tap never starts anything. The data on this device is removed
 * only for a tap in a window that is still open: after [DeleteAccountCommand.Dismissed] the teacher may have added to it.
 */
internal class DeleteAccountUIModelImpl(
    override val scope: CoroutineScope,
    private val accountService: AccountService,
    private val offers: DeletionOffers,
    private val deleteAccount: DeleteAccountUseCase,
    private val finishLocalDeletion: FinishLocalDeletionUseCase,
    private val cancelDeletion: CancelDeletionUseCase,
    private val confirmAccountGone: ConfirmAccountGoneUseCase,
    private val signOut: SignOutUseCase,
) : DeleteAccountUIModel {
    override val events: Channel<DeleteAccountUIEvent> = Channel(Channel.BUFFERED)
    private val state = MutableStateFlow(DeleteAccountUIState())
    override val uiState: StateFlow<DeleteAccountUIState> = state.asStateFlow()
    private val leaving = Channel<DeleteAccountCommand.DuringCall>(Channel.CONFLATED)
    private var isDismissed = false

    init {
        scope.launch { open() }
        scope.launch { accountService.browserSignIn.collect { waiting -> state.update { it.copy(browserCode = waiting?.code) } } }
    }

    override fun sendCommand(command: DeleteAccountCommand) {
        when {
            command is DeleteAccountCommand.DuringCall -> onDuringCall(command)
            !state.value.isBusy -> onCommand(command, state.value.step)
        }
    }

    private fun onDuringCall(command: DeleteAccountCommand.DuringCall) {
        when (command) {
            DeleteAccountCommand.OpenBrowserAgain -> accountService.openBrowserAgain()
            DeleteAccountCommand.CancelBrowser -> accountService.cancelBrowserSignIn()
            DeleteAccountCommand.ScreensLeft, DeleteAccountCommand.MayBeClosing -> leaving.trySend(command)
            DeleteAccountCommand.Dismissed -> isDismissed = true
        }
    }

    /** The button of another step can still send its command in the frame of the change. */
    private fun onCommand(command: DeleteAccountCommand, step: DeleteAccountStep) = when (step) {
        DeleteAccountStep.Confirm, is DeleteAccountStep.Finish -> onDeletion(command, step)
        DeleteAccountStep.SignInLost -> if (command == DeleteAccountCommand.AccountIsGone) sayAccountIsGone() else Unit
        DeleteAccountStep.LocalData, is DeleteAccountStep.LocalDataFailed -> onLocalData(command)
        DeleteAccountStep.DeletedElsewhere -> onDeletedElsewhere(command)
        is DeleteAccountStep.Done -> if (command == DeleteAccountCommand.ReadAgain) work { open() } else Unit
        DeleteAccountStep.Loading, DeleteAccountStep.Cancelled -> Unit
    }

    private fun onDeletion(command: DeleteAccountCommand, step: DeleteAccountStep) {
        when (command) {
            is DeleteAccountCommand.ChooseLocalData -> choose(command)
            is DeleteAccountCommand.ChooseShares -> state.update { it.copy(shares = it.shares?.copy(stops = command.stops)) }
            is DeleteAccountCommand.DeleteWithPassword ->
                if (command.password.isEmpty()) say(DeletionMessage.MissingPassword) else delete(SignInProof.Password(command.password))
            DeleteAccountCommand.DeleteWithGoogle -> delete(SignInProof.Google)
            DeleteAccountCommand.FinishDeleting -> if (step is DeleteAccountStep.Finish) delete(proof = null)
            DeleteAccountCommand.CancelDeletion -> if (step is DeleteAccountStep.Finish && step.canCancel == true) cancel(step)
            DeleteAccountCommand.SignOut -> if (step is DeleteAccountStep.Finish) leaveAccount()
            else -> Unit
        }
    }

    private fun onLocalData(command: DeleteAccountCommand) {
        when (command) {
            DeleteAccountCommand.KeepLocalData -> work { finishOnDevice(removes = false, isAccountDeletedNow = false) }
            DeleteAccountCommand.RemoveLocalData ->
                if (state.value.canRemove) work { finishOnDevice(removes = true, isAccountDeletedNow = false) }
            DeleteAccountCommand.ReadAgain -> work { open() }
            else -> Unit
        }
    }

    private fun onDeletedElsewhere(command: DeleteAccountCommand) {
        when (command) {
            is DeleteAccountCommand.ChooseLocalData -> choose(command)
            DeleteAccountCommand.ContinueAsChosen -> {
                val removes = state.value.removesLocalData
                work { finishOnDevice(removes, isAccountDeletedNow = false) }
            }
            else -> Unit
        }
    }

    private fun choose(command: DeleteAccountCommand.ChooseLocalData) =
        state.update { it.copy(removesLocalData = command.removes && it.canRemove) }

    private suspend fun open() {
        val offer = offers.current() ?: return events.send(DeleteAccountUIEvent.Finished)
        show(offer)
        // Nothing to choose, so nothing to ask: this only ends the deletion.
        val isOthersData = offer.step.isAboutLocalData && offer.overview != null && !offer.canRemove
        if (isOthersData) finishOnDevice(removes = false, isAccountDeletedNow = false)
    }

    private val DeleteAccountStep.isAboutLocalData: Boolean
        get() = this == DeleteAccountStep.LocalData || this == DeleteAccountStep.DeletedElsewhere

    /** Nothing may suspend before the use case, or a browser blocks the pop-up. */
    private fun delete(proof: SignInProof?) = work {
        val removes = state.value.removesLocalData
        deleteAccount(removes, state.value.sharesChoice, proof).fold(
            ifLeft = { onProblem(it) },
            ifRight = { finishOnDevice(removes, isAccountDeletedNow = true) },
        )
    }

    private suspend fun onProblem(problem: DeleteAccountProblem) {
        when (problem) {
            is DeleteAccountProblem.NotStarted -> say(problem.cause.refused(isNothingChanged = true))
            DeleteAccountProblem.NotStored -> say(DeletionMessage.NotStored)
            is DeleteAccountProblem.NeedsProof -> askForProof(problem)
            is DeleteAccountProblem.Unfinished -> showUnfinished(problem.cause)
            DeleteAccountProblem.EarlierDataFirst -> open()
            is DeleteAccountProblem.SharesToConfirm -> state.update { it.askingAboutShares(problem.items) }
            DeleteAccountProblem.SharesNotStopped -> showSharesNotStopped()
            is DeleteAccountProblem.SharesSettled -> showSharesSettled(problem.shares)
        }
    }

    /**
     * A refused proof of a new deletion comes here also when the record cannot be read. That does not show that deleting has
     * begun, so the step changes only if the offer, read again, says so.
     */
    private suspend fun askForProof(problem: DeleteAccountProblem.NeedsProof) {
        val cause = problem.cause
        val step = state.value.step
        val begun = when {
            step is DeleteAccountStep.Finish -> step
            cause == null -> DeleteAccountStep.Finish(canCancel = false)
            else -> offers.current()?.step as? DeleteAccountStep.Finish
        }
        val message = cause?.refused(isNothingChanged = false)
        state.update {
            val asked = it.copy(step = begun?.copy(asksForProof = true) ?: step, message = message)
            problem.settledShares?.let(asked::withSettledShares) ?: asked.copy(settledShares = null)
        }
    }

    /** The offer is read again, because the sign-in may be over or the server may have begun. */
    private suspend fun showUnfinished(cause: AccountError) {
        val offer = offers.current()?.takeUnless { it.step == DeleteAccountStep.Confirm }
            ?: state.value.copy(step = state.value.step.finishWithoutAnswer(), shares = null)
        show(if (offer.step is DeleteAccountStep.Finish) offer.copy(message = DeletionMessage.Failed(cause)) else offer)
    }

    /** Nobody said what is open: only what was already known to be impossible to undo stays so. */
    private fun DeleteAccountStep.finishWithoutAnswer() =
        DeleteAccountStep.Finish(canCancel = (this as? DeleteAccountStep.Finish)?.canCancel?.takeUnless { it })

    /** Read again, so the box says how many are left. */
    private suspend fun showSharesNotStopped() {
        val offer = offers.current()?.takeIf { it.step is DeleteAccountStep.Finish } ?: state.value.copy(shares = null)
        // "Untick the box" only where there is one.
        val message = if (offer.shares != null) {
            DeletionMessage.SharesNotStopped
        } else {
            DeletionMessage.Failed(AccountError.Unexpected("shares-not-stopped"))
        }
        show(offer.copy(step = state.value.step.pastTheMarker(), message = message))
    }

    private fun showSharesSettled(settled: SharesChoice) = state.update {
        it.withSettledShares(settled).copy(step = it.step.pastTheMarker(), message = DeletionMessage.SharesSettled)
    }

    private suspend fun finishOnDevice(removes: Boolean, isAccountDeletedNow: Boolean) {
        // The record stays, and the notice, or this window if it is still open, asks again with the counts of then.
        if (removes && !leaveScreens()) return if (isDismissed) Unit else open()
        val step = when (finishLocalDeletion(removes)) {
            LocalDeletionResult.Done ->
                DeleteAccountStep.Done(if (removes) LocalDataEnd.Removed else LocalDataEnd.Kept, isAccountDeletedNow)
            LocalDeletionResult.OtherAccount -> DeleteAccountStep.Done(LocalDataEnd.OtherAccounts, isAccountDeletedNow)
            LocalDeletionResult.Failed -> DeleteAccountStep.LocalDataFailed(removes)
        }
        state.update { it.copy(step = step) }
    }

    /** False if the window was closed, or may be closing, also while the screens were closing: then nothing may be removed. */
    private suspend fun leaveScreens(): Boolean {
        if (isDismissed) return false
        events.send(DeleteAccountUIEvent.LeaveScreens)
        val answer = leaving.receive()
        return answer == DeleteAccountCommand.ScreensLeft && !isDismissed
    }

    private fun cancel(step: DeleteAccountStep.Finish) = work {
        when (cancelDeletion()) {
            CancelDeletionResult.Cancelled -> state.update { it.copy(step = DeleteAccountStep.Cancelled) }
            CancelDeletionResult.TooLate ->
                state.update { it.copy(step = step.copy(canCancel = false), message = DeletionMessage.TooLateToCancel) }
            CancelDeletionResult.Unknown -> say(DeletionMessage.NoAnswerToCancel)
        }
    }

    private fun sayAccountIsGone() = work {
        val isTaken = confirmAccountGone().isSome()
        open()
        if (!isTaken) say(DeletionMessage.Failed(AccountError.Unexpected("not-confirmed")))
    }

    private fun leaveAccount() = work {
        signOut().fold(ifLeft = { say(DeletionMessage.Failed(it)) }, ifRight = { events.send(DeleteAccountUIEvent.Finished) })
    }

    private fun show(offer: DeleteAccountUIState) = state.update { offer.copy(isBusy = it.isBusy, browserCode = it.browserCode) }

    private fun say(message: DeletionMessage?) = state.update { it.copy(message = message) }

    /** Busy is set before the coroutine starts, so a second tap in the same frame is already ignored. */
    private fun work(call: suspend () -> Unit) {
        state.update { it.copy(isBusy = true, message = null) }
        scope.launch {
            try {
                call()
            } finally {
                state.update { it.copy(isBusy = false) }
            }
        }
    }

    /** Null for a dialog that the teacher closed: they know, so nothing is shown. */
    private fun ConfirmSignInError.refused(isNothingChanged: Boolean): DeletionMessage? =
        if (this == ConfirmSignInError.Cancelled) null else DeletionMessage.ProofRefused(this, isNothingChanged)
}
