package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.SyncService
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
 * only after the screens are closed and while the window is still there. The terms for students' data have no sign-out: who
 * does not accept them stays signed in without sync.
 */
internal class FirstSyncUIModelImpl(
    override val scope: CoroutineScope,
    private val setup: SyncSetup,
    sync: SyncService,
    private val signOut: SignOutUseCase,
    private val clock: Clock,
) : FirstSyncUIModel {
    override val events: Channel<FirstSyncUIEvent> = Channel(Channel.BUFFERED)
    private val mutableState = MutableStateFlow(FirstSyncUIState())
    override val uiState: StateFlow<FirstSyncUIState> = mutableState.asStateFlow()

    private var memory = FirstSyncMemory()
    private var state: SyncSetupState = SyncSetupState.Off
    private var isAccountWindowOpen = false
    private var hasPauseCard = false
    private var presentation = 0
    private var progressDelay: Job? = null

    init {
        scope.launch { setup.state.collect(::follow) }
        scope.launch {
            sync.hasPauseCard().collect {
                hasPauseCard = it
                render()
            }
        }
    }

    override fun sendCommand(command: FirstSyncCommand) {
        when (command) {
            is FirstSyncCommand.ChooseAccountOnly -> choose { copy(usesAccountOnly = command.usesAccountOnly) }
            is FirstSyncCommand.ChooseReplace -> choose { copy(replaces = command.replaces) }
            FirstSyncCommand.Continue -> onContinue()
            FirstSyncCommand.Cancel -> cancel()
            FirstSyncCommand.NotNow -> notNow()
            FirstSyncCommand.Dismissed -> onDismissed()
            FirstSyncCommand.ScreensLeft -> send()
            FirstSyncCommand.MayBeClosing -> presentAgain()
            FirstSyncCommand.TryAgain -> tryAgain()
            FirstSyncCommand.Close -> remember { copy(nothingChanged = null, isRetrying = false, isPostponed = true) }
            FirstSyncCommand.ContinueInBackground -> remember { copy(isProgressHidden = true) }
            is FirstSyncCommand.AccountWindowOpen -> onAccountWindow(command.isOpen)
        }
    }

    private fun follow(reached: SyncSetupState) {
        memory = memory.after(previous = state, reached = reached)
        state = reached
        watchDuration(reached)
        render()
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
            is FirstSyncStep.BothHaveData, is FirstSyncStep.StudentDataTerms -> leaveScreens(step)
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
        scope.launch { answered(setup.answer(step)) }
    }

    /** The engine can report its new state before or after the answer returns, so both read the one it has now. */
    private fun answered(answer: SyncSetupAnswer) {
        // Signed out meanwhile: the answer belongs to a sign-in that is gone.
        if (memory.answer != AnswerStage.Sent) return
        state = setup.state.value
        remember { afterAnswer(answer, state) }
    }

    private fun onDismissed() {
        when (uiState.value.step) {
            is FirstSyncStep.StudentDataTerms -> notNow()
            // Nothing is edited while an answer or a sign-out runs: a sheet which was swiped away comes back.
            is FirstSyncStep.Question ->
                if (memory.answer == AnswerStage.Sent || memory.isSigningOut) showAgain() else cancel()
            is FirstSyncStep.NothingChanged -> sendCommand(FirstSyncCommand.Close)
            is FirstSyncStep.Progress -> sendCommand(FirstSyncCommand.ContinueInBackground)
            FirstSyncStep.Hidden -> Unit
        }
    }

    /** What is sent cannot be taken back, so the window stays; before that nothing was accepted. */
    private fun notNow() {
        if (uiState.value.step !is FirstSyncStep.StudentDataTerms) return
        if (memory.answer == AnswerStage.Sent) showAgain() else remember { afterNotNow() }
    }

    private fun showAgain() {
        presentation++
        render()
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

    /** The step stays until the engine reaches something else: offline still, it must not just go away. */
    private fun tryAgain() {
        val reached = state
        val isWaiting = reached is SyncSetupState.NotNow
        if (isWaiting || reached == SyncSetupState.Looking) {
            remember { copy(isRetrying = true, isPostponed = false) }
        } else {
            remember { copy(nothingChanged = null, isPostponed = false) }
        }
        if (isWaiting) setup.retry()
    }

    /**
     * An account window which closes was opened by the teacher, who did something about the account: a question that was put off
     * by "Not now", or by "Close" on "Nothing was changed", may show again. Not after the settings, which have other reasons.
     */
    private fun onAccountWindow(isOpen: Boolean) {
        val hasClosed = isAccountWindowOpen && !isOpen
        isAccountWindowOpen = isOpen
        if (hasClosed) remember { copy(isPostponed = false) }
    }

    private fun remember(change: FirstSyncMemory.() -> FirstSyncMemory) {
        memory = memory.change()
        render()
    }

    private fun stepAfter(shown: FirstSyncStep): FirstSyncStep {
        val step = firstSyncStep(state, memory, shown, clock.now().toEpochMilliseconds())
        return if (hasPauseCard && step is FirstSyncStep.Progress) FirstSyncStep.Hidden else step
    }

    private fun render() {
        mutableState.update { previous ->
            FirstSyncUIState(
                step = stepAfter(previous.step),
                isBusy = memory.answer != AnswerStage.None || memory.isSigningOut ||
                    memory.isRetrying && state == SyncSetupState.Looking,
                hasSignOutFailed = memory.hasSignOutFailed,
                presentation = presentation,
            )
        }
    }
}
