package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration

/** A [SyncWorker] over a [ScriptedRound], in virtual time. By default a visible desktop app without a stream. */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkerRun(
    private val scope: TestScope,
    runsWhileHidden: Boolean = true,
    isVisible: Boolean = true,
    backgroundTime: BackgroundTime = BackgroundTime { it() },
) {
    val round = ScriptedRound { scope.currentTime }
    val visibility = FakeAppVisibility(runsWhileHidden, isVisible)
    private val starts = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    private val doorbell = MutableSharedFlow<DoorbellSignal>(extraBufferCapacity = 64)
    private val newestEntry = MutableStateFlow(100L)
    private val worker = SyncWorker(
        round = round,
        signals = WorkerSignals(starts, doorbell, newestEntry, visibility),
        backgroundTime = backgroundTime,
        timeSource = scope.testScheduler.timeSource,
    )

    val isStreamOpen: Boolean get() = doorbell.subscriptionCount.value > 0
    val isRunning: Boolean get() = worker.progress.value.isRunning
    val lastResult: RoundResult? get() = worker.progress.value.last

    fun begin(): Job = scope.backgroundScope.launch { worker.run() }.also { scope.runCurrent() }

    /** Also runs what is due at the end of [duration]. */
    fun pass(duration: Duration) {
        scope.advanceTimeBy(duration)
        scope.runCurrent()
    }

    fun edit() = now { newestEntry.value++ }

    fun ring() = now { doorbell.tryEmit(DoorbellSignal.Rang) }

    fun loseStream() = now { doorbell.tryEmit(DoorbellSignal.Lost) }

    fun askForStart() = now { starts.tryEmit(Unit) }

    fun show(isVisible: Boolean) = now { visibility.isVisible.value = isVisible }

    private fun now(signal: () -> Unit) {
        signal()
        scope.runCurrent()
    }
}
