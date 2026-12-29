package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/** A first sync that is over sooner needs no window. */
private val PROGRESS_AFTER = 1.seconds

/**
 * Cancel and "Go back" are the sign-out: before an answer nothing is written, so there is nothing to undo. An answer is sent
 * only after the screens are closed and while the window is still there.
 */
internal class FirstSyncUIModelImpl(
    override val scope: CoroutineScope,
    private val setup: SyncSetup,
    private val signOut: SignOutUseCase,
    private val clock: Clock,
) : FirstSyncUIModel {
    override val events: Channel<FirstSyncUIEvent> = Channel(Channel.BUFFERED)
    private val mutableState = MutableStateFlow(FirstSyncUIState())
    override val uiState: StateFlow<FirstSyncUIState> = mutableState.asStateFlow()

    private var memory = FirstSyncMemory()
    private var state: SyncSetupState = SyncSetupState.Off
    private var isAllowed = true
    private var presentation = 0
    private var progressDelay: Job? = null

    init {
        scope.launch { setup.state.collect(::follow) }
    }

    override fun sendCommand(command: FirstSyncCommand) {
        when (command) {
            is FirstSyncCommand.ChooseAccountOnly -> choose { copy(usesAccountOnly = command.usesAccountOnly) }
            is FirstSyncCommand.ChooseReplace -> choose { copy(replaces = command.replaces) }
            FirstSyncCommand.Continue -> onContinue()
            FirstSyncCommand.Cancel -> cancel()
            FirstSyncCommand.Dismissed -> onDismissed()
            FirstSyncCommand.ScreensLeft -> send()
            FirstSyncCommand.MayBeClosing -> presentAgain()
            FirstSyncCommand.TryAgain -> tryAgain()
            FirstSyncCommand.Close -> remember { copy(nothingChanged = null, isPostponed = true) }
            FirstSyncCommand.ContinueInBackground -> remember { copy(isProgressHidden = true) }
            is FirstSyncCommand.Allow -> allow(command.isAllowed)
        }
    }

    private fun follow(reached: SyncSetupState) {
        val previous = state
        state = reached
        memory = when (reached) {
            // Signed out, or nothing to do: the next sign-in starts afresh.
            SyncSetupState.Off, SyncSetupState.WaitsForEmail -> FirstSyncMemory()
            SyncSetupState.Looking -> memory.copy(isNewSignIn = true)
            is SyncSetupState.Asks -> memory.newQuestion(previous)
            SyncSetupState.Done -> memory.copy(nothingChanged = null)
            else -> memory
        }
        watchDuration(reached)
        render()
    }

    private fun FirstSyncMemory.newQuestion(previous: SyncSetupState): FirstSyncMemory {
        val isNew = previous !is SyncSetupState.Asks && answer == AnswerStage.None
        return if (isNew) copy(isNewSignIn = true, usesAccountOnly = false, replaces = false) else copy(isNewSignIn = true)
    }

    private fun watchDuration(reached: SyncSetupState) {
        if (reached !is SyncSetupState.SettingUp) {
            progressDelay?.cancel()
            progressDelay = null
        } else if (progressDelay == null) {
            progressDelay = scope.launch {
                delay(PROGRESS_AFTER)
                remember { copy(isProgressDue = true) }
            }
        }
    }

    private fun choose(change: FirstSyncMemory.() -> FirstSyncMemory) {
        if (!uiState.value.isBusy) remember(change)
    }

    private fun onContinue() {
        if (uiState.value.isBusy) return
        when (val step = uiState.value.step) {
            is FirstSyncStep.OtherAccount -> if (step.replaces) leaveScreens(step) else cancel()
            is FirstSyncStep.BothHaveData -> leaveScreens(step)
            else -> Unit
        }
    }

    private fun leaveScreens(question: FirstSyncStep.Question) {
        remember { copy(answer = AnswerStage.LeavingScreens, answering = question, hasSignOutFailed = false) }
        events.trySend(FirstSyncUIEvent.LeaveScreens)
    }

    private fun send() {
        val step = memory.answering?.takeIf { memory.answer == AnswerStage.LeavingScreens } ?: return
        remember { copy(answer = AnswerStage.Sent, hasAnswered = true, isProgressHidden = false, isAskedAgain = false) }
        scope.launch {
            val answer = when (step) {
                is FirstSyncStep.BothHaveData ->
                    if (step.usesAccountOnly) setup.useAccountData(step.question) else setup.combine(step.question)
                is FirstSyncStep.OtherAccount -> setup.replaceOtherData(step.question)
            }
            answered(answer)
        }
    }

    /** The engine can report its new state before or after the answer returns, so both read the one it has now. */
    private fun answered(answer: SyncSetupAnswer) {
        // Signed out meanwhile: the answer belongs to a sign-in that is gone.
        if (memory.answer != AnswerStage.Sent) return
        state = setup.state.value
        val obstacle = (state as? SyncSetupState.NotNow)?.reason
        val isAskedAgain = answer == SyncSetupAnswer.AskedAgain
        memory = memory.copy(
            answer = AnswerStage.None,
            isDismissedWhileSent = false,
            hasAnswered = answer == SyncSetupAnswer.Done,
            isAskedAgain = isAskedAgain,
            // Consent to what was shown before is none to what is shown now.
            usesAccountOnly = memory.usesAccountOnly && !isAskedAgain,
            replaces = memory.replaces && !isAskedAgain,
            nothingChanged = if (answer == SyncSetupAnswer.Done) null else obstacle,
        )
        presentation++
        render()
    }

    private fun onDismissed() {
        when (uiState.value.step) {
            is FirstSyncStep.Question -> if (memory.answer == AnswerStage.Sent) {
                remember { copy(isDismissedWhileSent = true) }
            } else {
                cancel()
            }
            is FirstSyncStep.NothingChanged -> sendCommand(FirstSyncCommand.Close)
            is FirstSyncStep.Progress -> sendCommand(FirstSyncCommand.ContinueInBackground)
            FirstSyncStep.Hidden -> Unit
        }
    }

    private fun cancel() {
        if (memory.answer == AnswerStage.Sent || memory.isSigningOut) return
        remember { copy(answer = AnswerStage.None, isSigningOut = true, hasSignOutFailed = false) }
        scope.launch {
            val hasFailed = signOut().isLeft()
            if (hasFailed) presentation++
            remember { copy(isSigningOut = false, hasSignOutFailed = hasFailed) }
        }
    }

    private fun presentAgain() {
        if (memory.answer != AnswerStage.LeavingScreens) return
        presentation++
        remember { copy(answer = AnswerStage.None) }
    }

    private fun tryAgain() {
        remember { copy(nothingChanged = null, isPostponed = false) }
        setup.retry()
    }

    /** An account window which closes was opened by the teacher: a postponed question may show again. */
    private fun allow(allowed: Boolean) {
        val isFreed = allowed && !isAllowed
        isAllowed = allowed
        if (isFreed) remember { copy(isPostponed = false) }
    }

    private fun remember(change: FirstSyncMemory.() -> FirstSyncMemory) {
        memory = memory.change()
        render()
    }

    private fun render() {
        mutableState.update { previous ->
            FirstSyncUIState(
                step = firstSyncStep(state, memory, previous.step, clock.now().toEpochMilliseconds()),
                isBusy = memory.answer != AnswerStage.None || memory.isSigningOut,
                hasSignOutFailed = memory.hasSignOutFailed,
                presentation = presentation,
            )
        }
    }
}
