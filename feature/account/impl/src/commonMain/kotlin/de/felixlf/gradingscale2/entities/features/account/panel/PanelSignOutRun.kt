package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The sign-out of the panel, with the data kept or removed. The first call of a removal already removes when nothing would
 * be lost, so before every one the screens are left and the window must still be open. What would be lost is passed on only
 * from the question that named it.
 */
internal class PanelSignOutRun(
    private val scope: CoroutineScope,
    private val local: MutableStateFlow<PanelLocal>,
    private val session: StateFlow<AccountSession>,
    private val offer: SignOutOffer,
    private val signOutOfDevice: SignOutOfDeviceUseCase,
    private val askWhetherAccountIsGone: AskWhetherAccountIsGoneUseCase,
    private val askToLeaveScreens: () -> Unit,
    private val onSignedOut: () -> Unit,
    private val openDeletion: () -> Unit,
    private val onEnded: () -> Unit,
) {
    private val leaving = Channel<Boolean>(Channel.CONFLATED)
    private var isDismissed = false
    private var isOpening = false

    /** True until the answer of a sign-out has been taken; the session can be gone long before. */
    val isUnanswered: Boolean get() = local.value.signOut.let { it != null && (it.isRunning || it.step == SignOutStep.DataKept) }

    fun ask() {
        if (isOpening || local.value.signOut != null) return
        isOpening = true
        scope.launch {
            val canRemove = !local.value.isDeletionFound && offer.canRemove(session.value.knownUid)
            local.update { it.copy(signOut = PanelSignOut(SignOutStep.Choice(canRemove))) }
            isOpening = false
        }
    }

    fun choose(removes: Boolean) = update { signOut ->
        val choice = signOut.step as? SignOutStep.Choice
        if (choice == null || signOut.isRunning) signOut else signOut.copy(step = choice.copy(removes = removes && choice.canRemove))
    }

    fun staySignedIn() = local.update { current ->
        current.copy(signOut = current.signOut?.takeIf { it.isRunning || it.step == SignOutStep.DataKept })
    }

    /** Does what the choice says. */
    fun signOut() {
        val choice = local.value.signOut?.step as? SignOutStep.Choice ?: return
        if (choice.removes) remove(SignOutLoss()) else keep()
    }

    fun signOutAndKeep() {
        val step = local.value.signOut?.step
        if (step is SignOutStep.MayLose || step is SignOutStep.OnlyKeep) keep()
    }

    /** [loss] comes from the button, which can still belong to an earlier question. */
    fun signOutAndLose(loss: SignOutLoss) {
        if (local.value.signOut?.step == SignOutStep.MayLose(loss)) remove(loss)
    }

    fun close() {
        if (local.value.signOut?.step == SignOutStep.DataKept) onSignedOut()
    }

    fun onScreensLeft(isWindowOpen: Boolean) {
        leaving.trySend(isWindowOpen)
    }

    fun onDismissed() {
        isDismissed = true
        update { it.copy(reopensWindow = false) }
    }

    private fun keep() = run {
        signOutOfDevice(SignOutData.Keep).fold(ifLeft = { onProblem(it) }, ifRight = { onSignedOut() })
    }

    private fun remove(accepted: SignOutLoss) = run {
        if (!leaveScreens()) return@run onNotCalled()
        signOutOfDevice(SignOutData.Remove(accepted)).fold(
            // Whatever ended the session, the data that should have gone is still here.
            ifLeft = { if (session.value == AccountSession.SignedOut) answer(PanelSignOut(SignOutStep.DataKept)) else onProblem(it) },
            ifRight = { result ->
                when (result) {
                    SignOutResult.Done -> onSignedOut()
                    SignOutResult.DataKept -> answer(PanelSignOut(SignOutStep.DataKept))
                }
            },
        )
    }

    /** False if the window was closed or may be closing: then nothing may be removed. */
    private suspend fun leaveScreens(): Boolean {
        askToLeaveScreens()
        return leaving.receive() && !isDismissed
    }

    /** A closed window asks nothing; one that is still open asks again. */
    private fun onNotCalled() = local.update { current ->
        current.copy(signOut = current.signOut?.copy(isRunning = false)?.takeUnless { isDismissed })
    }

    private suspend fun onProblem(problem: SignOutProblem) {
        when (problem) {
            is SignOutProblem.MayLose -> answer(PanelSignOut(SignOutStep.MayLose(problem.loss)))
            SignOutProblem.NotOnServer -> answer(PanelSignOut(SignOutStep.OnlyKeep(OnlyKeepReason.NotOnServer)))
            SignOutProblem.AccountDeleted -> onDeletionFound()
            is SignOutProblem.NotSignedOut -> local.value.signOut?.let { answer(it.copy(isRunning = false, hasFailed = true)) }
        }
        onEnded()
    }

    /**
     * The marker says only that a deletion has begun. Gone: the question about the data is stored, and it is asked instead of
     * this one. Still there: it can be finished here. For a closed window that waits until the teacher has read about it.
     */
    private suspend fun onDeletionFound() {
        // The panel's card then leads to finishing it.
        local.update { it.copy(isDeletionFound = true) }
        val opensDeletion = when (askWhetherAccountIsGone()) {
            LoginState.Gone -> true
            LoginState.Exists -> !isDismissed
            LoginState.Unclear -> false
        }
        if (opensDeletion) openDeletion() else answer(PanelSignOut(SignOutStep.OnlyKeep(OnlyKeepReason.AccountBeingDeleted)))
    }

    /** A window which was closed during the call comes back with it. */
    private fun answer(signOut: PanelSignOut) {
        update { signOut.copy(reopensWindow = isDismissed) }
        isDismissed = false
    }

    private fun update(change: (PanelSignOut) -> PanelSignOut) = local.update { it.copy(signOut = it.signOut?.let(change)) }

    /**
     * Running is set before the coroutine starts, so a second tap in the same frame is already ignored. So is a tap on a
     * window which has just been closed.
     */
    private fun run(call: suspend () -> Unit) {
        if (local.value.signOut?.isRunning != false || isDismissed) return
        update { it.copy(isRunning = true, hasFailed = false) }
        scope.launch { call() }
    }
}
