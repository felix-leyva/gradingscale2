package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class NextRoundRuleTest {
    /** The wait for every stream and visibility, as `stream visible|hidden`. */
    private fun waits(last: RoundResult, failuresInARow: Int): Map<String, Duration> = StreamHealth.entries.flatMap { stream ->
        listOf(true, false).map { isVisible ->
            "$stream ${if (isVisible) "visible" else "hidden"}" to waitAfter(last, failuresInARow, stream, isVisible)
        }
    }.toMap()

    @Test
    fun after_a_good_round_only_a_visible_app_without_a_proven_stream_asks_every_30_seconds() = assertEquals(
        mapOf(
            "Down visible" to 30.seconds,
            "Down hidden" to 10.minutes,
            "JustConnected visible" to 30.seconds,
            "JustConnected hidden" to 10.minutes,
            "Up visible" to 10.minutes,
            "Up hidden" to 10.minutes,
        ),
        waits(RoundResult.Done, failuresInARow = 0),
    )

    @Test
    fun failures_double_the_wait_up_to_five_minutes() {
        val expected = mapOf(1 to 2, 2 to 4, 3 to 8, 4 to 16, 5 to 32, 6 to 64, 7 to 128, 8 to 256, 9 to 300, 10 to 300, 1_000 to 300)
        listOf(RoundResult.Unreachable, RoundResult.TryLater).forEach { failure ->
            assertEquals(expected, expected.mapValues { (failures, _) -> seconds(failure, failures) }, "$failure")
        }
    }

    private fun seconds(failure: RoundResult, failuresInARow: Int): Int =
        waitAfter(failure, failuresInARow, StreamHealth.Down, isVisible = true).inWholeSeconds.toInt()

    /** A stream that connects and dies again must not lead to one round after the other. */
    @Test
    fun a_stream_does_not_shorten_the_wait_after_a_failure() =
        listOf(RoundResult.Unreachable, RoundResult.TryLater).forEach { failure ->
            assertEquals(setOf(8.seconds), waits(failure, failuresInARow = 3).values.toSet(), "$failure")
        }

    @Test
    fun a_pause_is_looked_at_again_without_a_restart() =
        (SyncPause.entries.map { RoundResult.Paused(it) } + RoundResult.FullResyncNeeded).forEach { result ->
            assertEquals(setOf(10.minutes), waits(result, failuresInARow = 0).values.toSet(), "$result")
        }
}
