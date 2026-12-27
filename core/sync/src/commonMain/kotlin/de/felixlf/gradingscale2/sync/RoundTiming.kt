package de.felixlf.gradingscale2.sync

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** A ring says that the server may be back, but a stream that dies after each ring must not cause a round every 2 s. */
private val LONGEST_BACKOFF_AFTER_RING = 30.seconds

/** When the next round is due: [waitAfter], and everything that shortens it. Not thread-safe: it belongs to one coroutine. */
internal class RoundTiming(
    private val timeSource: TimeSource,
    private val runsWhileHidden: Boolean,
    private var isVisible: Boolean,
    newestEntry: Long,
) {
    private val stream = StreamWatch()
    private val changes = LocalChangeWatch(newestEntry)
    private var isStartAskedFor = true
    private var last: RoundResult = RoundResult.Done
    private var endOfLast: TimeMark = timeSource.markNow()
    private var failuresInARow = 0

    fun onSignal(signal: LoopSignal) = when (signal) {
        LoopSignal.Start -> askForStart()
        is LoopSignal.Doorbell -> stream.onSignal(signal.signal)
        is LoopSignal.Entry -> changes.onEntry(signal.newestEntry, signal.at)
        is LoopSignal.Visibility -> onVisibility(signal.isVisible)
    }

    fun onRoundBegins() {
        isStartAskedFor = false
        stream.onRoundBegins()
        changes.onRoundBegins()
    }

    fun onRoundEnds(result: RoundResult) {
        last = result
        endOfLast = timeSource.markNow()
        failuresInARow = if (result.isFailure()) failuresInARow + 1 else 0
    }

    /** Zero or less: now. Infinite: not before another signal. */
    fun remaining(): Duration = when {
        !isVisible && !runsWhileHidden -> Duration.INFINITE
        isStartAskedFor -> Duration.ZERO
        last == RoundResult.Done -> remainingAfterDone()
        last.isFailure() && stream.hasRung -> untilAfter(minOf(longestWait(), LONGEST_BACKOFF_AFTER_RING))
        else -> untilAfter(longestWait())
    }

    private fun remainingAfterDone(): Duration =
        if (stream.hasNews) Duration.ZERO else minOf(untilAfter(longestWait()), changes.remaining())

    private fun longestWait(): Duration = waitAfter(last, failuresInARow, stream.health, isVisible)

    private fun untilAfter(wait: Duration): Duration = wait - endOfLast.elapsedNow()

    private fun onVisibility(isVisibleNow: Boolean) {
        if (isVisibleNow && !isVisible) askForStart()
        isVisible = isVisibleNow
    }

    /** Somebody or something says that it may work now, so the waits begin small again. */
    private fun askForStart() {
        isStartAskedFor = true
        failuresInARow = 0
    }

    private fun RoundResult.isFailure(): Boolean = this == RoundResult.Unreachable || this == RoundResult.TryLater
}
