package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class SyncWorkerVisibilityTest {
    private fun TestScope.phone(isVisible: Boolean = true, backgroundTime: BackgroundTime = BackgroundTime { it() }) =
        WorkerRun(this, runsWhileHidden = false, isVisible = isVisible, backgroundTime = backgroundTime)

    @Test
    fun a_hidden_phone_sends_once_closes_the_stream_and_rests() = runTest {
        val run = phone()
        run.begin()
        assertTrue(run.isStreamOpen)
        run.pass(10.seconds)
        run.show(false)
        run.pass(499.milliseconds)
        assertEquals(0, run.round.sends.size)
        run.pass(1.hours)
        assertEquals(listOf(10.5.seconds), run.round.sends)
        assertFalse(run.isStreamOpen)
        run.edit()
        run.askForStart()
        run.pass(1.hours)
        assertEquals(1, run.round.runs.size)
        assertEquals(1, run.round.sends.size)
        run.show(true)
        assertTrue(run.isStreamOpen)
        assertEquals(2, run.round.runs.size)
    }

    @Test
    fun a_phone_that_starts_hidden_does_nothing_until_it_is_visible() = runTest {
        val run = phone(isVisible = false)
        run.begin()
        run.pass(1.hours)
        assertEquals(0, run.round.sends.size)
        assertEquals(0, run.round.runs.size)
        assertFalse(run.isStreamOpen)
        run.show(true)
        assertEquals(listOf(1.hours), run.round.runs)
        run.show(false)
        run.pass(1.seconds)
        assertEquals(1, run.round.sends.size)
    }

    /** The loop still listens while the last send runs, but its rounds are over. */
    @Test
    fun a_ring_during_the_last_send_of_a_phone_starts_no_round() = runTest {
        val run = phone()
        run.begin()
        run.ring()
        run.round.sendDuration = 5.seconds
        run.show(false)
        run.pass(1.seconds)
        run.ring()
        run.pass(1.hours)
        assertEquals(1, run.round.runs.size)
        assertEquals(1, run.round.finishedSends)
    }

    @Test
    fun a_running_round_ends_before_the_last_send() = runTest {
        val run = phone()
        run.round.duration = 5.seconds
        run.begin()
        run.pass(1.seconds)
        run.show(false)
        run.pass(1.hours)
        assertEquals(1, run.round.finishedRuns)
        assertEquals(listOf(5.seconds), run.round.sends)
        assertEquals(1, run.round.runs.size)
    }

    @Test
    fun a_phone_stops_the_running_round_when_the_time_is_over() = runTest {
        val run = phone()
        run.round.duration = 1.hours
        run.begin()
        run.show(false)
        run.pass(25.seconds - 1.milliseconds)
        assertTrue(run.isRunning)
        run.pass(1.milliseconds)
        assertFalse(run.isRunning)
        assertFalse(run.isStreamOpen)
        run.pass(2.hours)
        assertEquals(0, run.round.finishedRuns)
        assertEquals(null, run.lastResult, "A cancelled round has no result")
        assertEquals(0, run.round.sends.size)
    }

    @Test
    fun the_last_send_stops_when_the_time_is_over() = runTest {
        val run = phone()
        run.round.sendDuration = 1.hours
        run.begin()
        run.show(false)
        run.pass(25.seconds)
        assertFalse(run.isStreamOpen)
        run.pass(2.hours)
        assertEquals(1, run.round.sends.size)
        assertEquals(0, run.round.finishedSends)
    }

    @Test
    fun the_system_can_end_the_time_earlier() = runTest {
        val run = phone(backgroundTime = { block -> withTimeoutOrNull(3.seconds) { block() } })
        run.round.sendDuration = 1.hours
        run.begin()
        run.show(false)
        run.pass(3.seconds)
        assertFalse(run.isStreamOpen)
        run.show(true)
        assertEquals(2, run.round.runs.size)
    }

    /** Otherwise the phone would stay awake, with an open stream, and the next hiding would send nothing. */
    @Test
    fun a_background_time_that_throws_or_lets_its_cancellation_out_does_no_harm() =
        listOf(CancellationException("over"), IllegalStateException()).forEach { failure ->
            runTest {
                val run = phone(backgroundTime = { block ->
                    withTimeoutOrNull(3.seconds) { block() }
                    throw failure
                })
                run.round.sendDuration = 10.seconds
                run.begin()
                repeat(2) {
                    run.show(false)
                    run.pass(3.seconds)
                    assertFalse(run.isStreamOpen, "$failure")
                    run.show(true)
                    assertTrue(run.isStreamOpen, "$failure")
                }
                assertEquals(2, run.round.sends.size)
                assertEquals(3, run.round.runs.size)
            }
        }

    @Test
    fun visible_again_during_the_last_send_starts_a_round_at_once() = listOf(true, false).forEach { runsWhileHidden ->
        runTest {
            val run = WorkerRun(this, runsWhileHidden)
            run.round.sendDuration = 10.seconds
            run.begin()
            run.show(false)
            run.pass(1.seconds)
            assertEquals(1, run.round.sends.size)
            run.show(true)
            assertEquals(listOf(0.seconds, 1.seconds), run.round.runs)
            assertEquals(0, run.round.finishedSends)
            run.pass(1.seconds)
            run.show(false)
            run.pass(1.seconds)
            assertEquals(2, run.round.sends.size, "The next hiding sends again")
        }
    }

    @Test
    fun a_change_saved_while_hiding_is_sent_by_the_same_last_send() = runTest {
        val run = phone()
        run.begin()
        run.show(false)
        run.pass(200.milliseconds)
        run.edit()
        run.pass(1.hours)
        assertEquals(listOf(500.milliseconds), run.round.sends)
    }

    /** Not for ever: the engine moves refused rows to the end of the queue, which looks like a change. */
    @Test
    fun a_change_during_the_last_send_makes_it_run_once_more_only() = runTest {
        val run = phone()
        run.round.sendDuration = 2.seconds
        run.begin()
        run.show(false)
        run.pass(1.seconds)
        run.edit()
        run.pass(2.seconds)
        run.edit()
        run.pass(1.hours)
        assertEquals(listOf(0.5.seconds, 2.5.seconds), run.round.sends)
    }

    /** The scripted send ends as FullResyncNeeded, which would be a wait of ten minutes. */
    @Test
    fun the_last_send_changes_neither_the_result_nor_the_failure_count() = runTest {
        val run = WorkerRun(this)
        run.round.result = RoundResult.Unreachable
        run.begin()
        run.pass(7.seconds)
        run.show(false)
        run.pass(1.seconds)
        assertEquals(1, run.round.sends.size)
        assertEquals(RoundResult.Unreachable, run.lastResult)
        run.pass(22.seconds)
        assertEquals(listOf(0, 2, 6, 14, 30).map { it.seconds }, run.round.runs)
    }

    @Test
    fun a_last_send_that_throws_does_no_harm() = runTest {
        val run = phone()
        run.begin()
        run.show(false)
        run.round.failure = IllegalStateException()
        run.pass(1.seconds)
        run.show(true)
        assertEquals(1, run.round.sends.size)
        assertEquals(2, run.round.runs.size)
    }

    @Test
    fun a_hidden_desktop_goes_on_with_the_fallback() = runTest {
        val run = WorkerRun(this)
        run.begin()
        run.show(false)
        run.pass(20.minutes)
        assertEquals(listOf(0, 10, 20).map { it.minutes }, run.round.runs)
        assertEquals(1, run.round.sends.size)
        assertTrue(run.isStreamOpen)
        run.edit()
        run.pass(1.5.seconds)
        assertEquals(4, run.round.runs.size)
    }
}
