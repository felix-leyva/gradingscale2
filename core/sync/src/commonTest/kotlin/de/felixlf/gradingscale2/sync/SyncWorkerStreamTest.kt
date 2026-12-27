package de.felixlf.gradingscale2.sync

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What the worker makes of the doorbell after good rounds. */
class SyncWorkerStreamTest {
    @Test
    fun without_a_stream_a_visible_app_asks_every_30_seconds() = runTest {
        val run = WorkerRun(this)
        run.begin()
        run.pass(90.seconds)
        assertEquals(listOf(0, 30, 60, 90).map { it.seconds }, run.round.runs)
    }

    @Test
    fun a_stream_that_connects_during_the_first_round_needs_one_more_and_then_only_the_fallback() = runTest {
        val run = WorkerRun(this)
        run.round.duration = 2.seconds
        run.begin()
        run.pass(1.seconds)
        run.ring()
        run.pass(60.minutes)
        assertEquals(listOf(0, 32, 634, 1_236, 1_838, 2_440, 3_042).map { it.seconds }, run.round.runs)
    }

    @Test
    fun a_ring_on_a_connected_stream_starts_a_round_at_once() = runTest {
        val run = WorkerRun(this)
        run.begin()
        run.ring()
        run.pass(1.seconds)
        assertEquals(1, run.round.runs.size, "The first ring says only that it is connected")
        run.ring()
        assertEquals(listOf(0.seconds, 1.seconds), run.round.runs)
        run.pass(1.seconds)
        run.ring()
        assertEquals(listOf(0, 1, 2).map { it.seconds }, run.round.runs)
    }

    @Test
    fun a_stream_that_dies_after_each_ring_leads_to_a_round_every_30_seconds() = runTest {
        val run = WorkerRun(this)
        run.begin()
        repeat(46) {
            run.ring()
            run.loseStream()
            run.pass(2.seconds)
        }
        assertEquals(listOf(0, 30, 60, 90).map { it.seconds }, run.round.runs)
    }

    /** 30 s since the last round, not since the loss. */
    @Test
    fun a_stream_lost_during_the_long_wait_brings_the_short_one_back() = runTest {
        val run = WorkerRun(this)
        run.begin()
        run.ring()
        run.pass(30.seconds)
        run.pass(10.seconds)
        run.loseStream()
        run.pass(19.seconds)
        assertEquals(2, run.round.runs.size)
        run.pass(1.seconds)
        assertEquals(listOf(0, 30, 60).map { it.seconds }, run.round.runs)
    }
}
