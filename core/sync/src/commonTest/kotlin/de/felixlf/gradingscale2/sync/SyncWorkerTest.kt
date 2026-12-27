package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val FAILURES = listOf(RoundResult.Unreachable, RoundResult.TryLater)
private val STANDSTILLS = SyncPause.entries.map { RoundResult.Paused(it) } + RoundResult.FullResyncNeeded

class SyncWorkerTest {
    /** One run for each result, after a first round that ended with it at 0 s. The stream is connected and proven. */
    private fun afterEach(results: List<RoundResult>, check: WorkerRun.(RoundResult) -> Unit) = results.forEach { result ->
        runTest {
            val run = WorkerRun(this)
            run.round.result = result
            run.begin()
            assertEquals(listOf(Duration.ZERO), run.round.runs, "$result")
            run.check(result)
        }
    }

    @Test
    fun a_wish_to_start_runs_at_once_after_every_result() =
        afterEach(FAILURES + STANDSTILLS + RoundResult.Done) { result ->
            pass(1.seconds)
            askForStart()
            assertEquals(listOf(0.seconds, 1.seconds), round.runs, "$result")
        }

    @Test
    fun visible_again_runs_at_once_after_every_result() =
        afterEach(FAILURES + STANDSTILLS + RoundResult.Done) { result ->
            show(false)
            pass(1.seconds)
            show(true)
            assertEquals(listOf(0.seconds, 1.seconds), round.runs, "$result")
        }

    @Test
    fun a_change_wakes_only_after_a_good_round() {
        afterEach(listOf(RoundResult.Done)) {
            edit()
            pass(1_499.milliseconds)
            assertEquals(1, round.runs.size)
            pass(1.milliseconds)
            assertEquals(listOf(0.seconds, 1.5.seconds), round.runs)
        }
        afterEach(FAILURES) { result ->
            edit()
            pass(1_999.milliseconds)
            assertEquals(1, round.runs.size, "$result")
            pass(1.milliseconds)
            assertEquals(listOf(0.seconds, 2.seconds), round.runs, "$result")
        }
        afterEach(STANDSTILLS) { result ->
            edit()
            pass(10.minutes - 1.milliseconds)
            assertEquals(1, round.runs.size, "$result")
            pass(1.milliseconds)
            assertEquals(listOf(0.minutes, 10.minutes), round.runs, "$result")
        }
    }

    @Test
    fun another_change_within_the_quiet_time_starts_it_again() = afterEach(listOf(RoundResult.Done)) {
        edit()
        pass(1_499.milliseconds)
        edit()
        pass(1_499.milliseconds)
        assertEquals(1, round.runs.size)
        pass(1.milliseconds)
        assertEquals(listOf(0.milliseconds, 2_999.milliseconds), round.runs)
    }

    /** Ten changes one second apart, the first at 1 s: sent 10 s after it, and the one after that on its own. */
    @Test
    fun steady_changes_do_not_hold_a_round_back_for_longer_than_ten_seconds() = afterEach(listOf(RoundResult.Done)) {
        repeat(10) {
            pass(1.seconds)
            edit()
        }
        assertEquals(1, round.runs.size)
        pass(1.seconds)
        assertEquals(listOf(0.seconds, 11.seconds), round.runs)
        edit()
        pass(1.5.seconds)
        assertEquals(12.5.seconds, round.runs.last())
    }

    @Test
    fun several_signals_at_once_give_one_round() = afterEach(listOf(RoundResult.Done)) {
        pass(1.seconds)
        edit()
        ring()
        pass(1.5.seconds)
        assertEquals(2, round.runs.size)
        pass(5.seconds)
        assertEquals(2, round.runs.size)
    }

    @Test
    fun a_signal_during_a_round_gives_exactly_one_more() {
        val signals = listOf<WorkerRun.() -> Unit>({ askForStart() }, { edit() }, { ring() })
        signals.forEachIndexed { index, signal ->
            runTest {
                val run = WorkerRun(this)
                run.ring()
                run.round.duration = 5.seconds
                run.begin()
                run.ring()
                run.pass(1.seconds)
                repeat(3) { run.signal() }
                assertTrue(run.isRunning)
                run.pass(9.seconds)
                assertEquals(listOf(0.seconds, 5.seconds), run.round.runs, "Signal $index")
                assertFalse(run.isRunning)
                run.pass(10.seconds)
                assertEquals(2, run.round.runs.size, "Signal $index")
            }
        }
    }

    @Test
    fun a_change_during_a_round_that_fails_waits_like_the_round() = runTest {
        val run = WorkerRun(this)
        run.round.duration = 5.seconds
        run.round.nextResults += RoundResult.TryLater
        run.begin()
        run.edit()
        run.pass(6_999.milliseconds)
        assertEquals(1, run.round.runs.size)
        run.pass(1.milliseconds)
        assertEquals(listOf(0.seconds, 7.seconds), run.round.runs)
        run.pass(10.seconds)
        assertEquals(2, run.round.runs.size, "The second round has sent it")
    }

    @Test
    fun waits_grow_with_every_failure_of_either_kind_and_begin_small_after_a_good_round() = runTest {
        val run = WorkerRun(this)
        run.round.nextResults += listOf(
            RoundResult.Unreachable,
            RoundResult.TryLater,
            RoundResult.Unreachable,
            RoundResult.Done,
            RoundResult.TryLater,
        )
        run.begin()
        run.pass(46.seconds)
        assertEquals(listOf(0, 2, 6, 14, 44, 46).map { it.seconds }, run.round.runs)
    }

    @Test
    fun a_wish_to_start_makes_the_waits_small_again() {
        val starts = listOf<WorkerRun.() -> Unit>(
            { askForStart() },
            {
                show(false)
                show(true)
            },
        )
        starts.forEach { start ->
            runTest {
                val run = WorkerRun(this)
                run.round.result = RoundResult.Unreachable
                run.begin()
                run.pass(10.seconds)
                assertEquals(listOf(0, 2, 6).map { it.seconds }, run.round.runs)
                run.start()
                run.pass(2.seconds)
                assertEquals(listOf(0, 2, 6, 10, 12).map { it.seconds }, run.round.runs)
            }
        }
    }

    /** The waits after 0, 2, 6, 14 and 30 s are not shortened, but the one of 64 s after 62 s is. */
    @Test
    fun a_stream_that_dies_after_each_ring_asks_an_unreachable_server_every_30_seconds_at_most() = FAILURES.forEach { failure ->
        runTest {
            val run = WorkerRun(this)
            run.round.result = failure
            run.begin()
            repeat(100) {
                run.ring()
                run.loseStream()
                run.pass(2.seconds)
            }
            assertEquals(listOf(0, 2, 6, 14, 30, 60, 90, 120, 150, 180), run.round.runs.map { it.inWholeSeconds.toInt() })
        }
    }

    @Test
    fun rings_during_refused_rows_start_a_round_every_30_seconds_at_most() = runTest {
        val run = WorkerRun(this)
        run.round.result = RoundResult.TryLater
        run.begin()
        repeat(40) {
            run.ring()
            run.pass(5.seconds)
        }
        assertEquals(listOf(0, 2, 6, 14, 30, 60, 90, 120, 150, 180), run.round.runs.map { it.inWholeSeconds.toInt() })
    }

    /** The count goes on, or the next wait without a ring would be 2 s. */
    @Test
    fun a_ring_does_not_start_the_failure_count_over() = runTest {
        val run = WorkerRun(this)
        run.round.result = RoundResult.Unreachable
        run.begin()
        run.pass(62.seconds)
        assertEquals(listOf(0, 2, 6, 14, 30, 62).map { it.seconds }, run.round.runs)
        run.ring()
        run.pass(30.seconds)
        assertEquals(92.seconds, run.round.runs.last())
        run.pass(127.seconds)
        assertEquals(92.seconds, run.round.runs.last())
        run.pass(1.seconds)
        assertEquals(220.seconds, run.round.runs.last())
    }

    @Test
    fun a_ring_does_not_end_a_pause() = afterEach(STANDSTILLS) { result ->
        ring()
        pass(1.seconds)
        ring()
        pass(9.minutes)
        assertEquals(1, round.runs.size, "$result")
    }

    /** Also a cancellation that is not the worker's own: a timeout let out of the engine would end sync without a trace. */
    @Test
    fun a_round_that_throws_is_a_failure() =
        listOf(IllegalStateException("Mia Muster 1.3"), CancellationException("a timeout inside")).forEach { failure ->
            runTest {
                val run = WorkerRun(this)
                run.round.failure = failure
                run.begin()
                assertEquals(RoundResult.TryLater, run.lastResult)
                assertFalse(run.isRunning)
                run.pass(2.seconds)
                assertEquals(listOf(0.seconds, 2.seconds), run.round.runs)
                assertEquals(RoundResult.Done, run.lastResult)
            }
        }

    @Test
    fun cancelling_ends_the_round_the_stream_and_the_worker() = runTest {
        val run = WorkerRun(this)
        run.round.duration = 5.seconds
        val job = run.begin()
        run.pass(1.seconds)
        assertTrue(run.isStreamOpen)
        job.cancel()
        run.pass(1.days)
        assertTrue(job.isCompleted)
        assertFalse(run.isStreamOpen)
        assertFalse(run.isRunning)
        assertEquals(1, run.round.runs.size)
        assertEquals(0, run.round.finishedRuns)
    }
}
