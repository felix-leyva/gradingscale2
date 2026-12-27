package de.felixlf.gradingscale2.sync

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val FALLBACK = 10.minutes
private val POLL_WITHOUT_STREAM = 30.seconds
private val LONGEST_BACKOFF = 5.minutes

/** The first power of two, in seconds, above [LONGEST_BACKOFF]. */
private const val LONGEST_BACKOFF_FAILURES = 9

/**
 * The longest time without a round, counted from the end of the last one. Every wake-up, a ring too, comes on top and can only
 * shorten it. [failuresInARow] includes [last].
 */
internal fun waitAfter(last: RoundResult, failuresInARow: Int, stream: StreamHealth, isVisible: Boolean): Duration = when (last) {
    RoundResult.Done -> if (stream != StreamHealth.Up && isVisible) POLL_WITHOUT_STREAM else FALLBACK
    RoundResult.Unreachable, RoundResult.TryLater -> backoff(failuresInARow)
    is RoundResult.Paused, RoundResult.FullResyncNeeded -> FALLBACK
}

/** 2, 4, 8 … 256 s, then 5 min. */
private fun backoff(failuresInARow: Int): Duration =
    (1 shl failuresInARow.coerceAtMost(LONGEST_BACKOFF_FAILURES)).seconds.coerceAtMost(LONGEST_BACKOFF)
