package de.felixlf.gradingscale2.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlin.time.TimeSource

/**
 * Round, wait, round. The signals only send into a channel, so all decisions are made in one coroutine and a signal during a
 * round is kept for the wait after it. It ends only by cancellation.
 */
internal class RoundLoop(
    private val rounds: SerialRounds,
    private val signals: WorkerSignals,
    private val timeSource: TimeSource,
) {
    suspend fun run(): Unit = coroutineScope {
        val timing = RoundTiming(
            timeSource = timeSource,
            runsWhileHidden = signals.visibility.runsWhileHidden,
            isVisible = signals.visibility.isVisible.value,
            newestEntry = signals.newestEntry.value,
        )
        val inbox = Channel<LoopSignal>(Channel.UNLIMITED)
        listen(inbox)
        while (true) {
            waitUntilDue(timing, inbox)
            timing.onRoundBegins()
            timing.onRoundEnds(rounds.run())
        }
    }

    private fun CoroutineScope.listen(inbox: Channel<LoopSignal>) {
        forward(signals.starts, inbox) { LoopSignal.Start }
        forward(signals.doorbell, inbox) { LoopSignal.Doorbell(it) }
        forward(signals.newestEntry, inbox) { LoopSignal.Entry(it, timeSource.markNow()) }
        forward(signals.visibility.isVisible, inbox) { LoopSignal.Visibility(it) }
    }

    private fun <T> CoroutineScope.forward(flow: Flow<T>, inbox: Channel<LoopSignal>, toSignal: (T) -> LoopSignal) {
        launch { flow.collect { inbox.send(toSignal(it)) } }
    }

    /** Reads all that has arrived before it decides, so that several signals at once give one round. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun waitUntilDue(timing: RoundTiming, inbox: Channel<LoopSignal>) {
        while (true) {
            val arrived = inbox.tryReceive().getOrNull()
            val remaining = timing.remaining()
            when {
                arrived != null -> timing.onSignal(arrived)
                !remaining.isPositive() -> return
                else -> select {
                    inbox.onReceive { timing.onSignal(it) }
                    onTimeout(remaining) {}
                }
            }
        }
    }
}
