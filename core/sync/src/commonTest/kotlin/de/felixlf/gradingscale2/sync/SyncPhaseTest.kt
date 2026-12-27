package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncPhaseTest {
    /** Idle or running, with nothing or one row waiting. */
    private fun phases(last: RoundResult?): List<SyncPhase> = listOf(false, true).flatMap { isRunning ->
        listOf(0, 1).map { waiting -> syncPhaseOf(last, isRunning, waiting) }
    }

    /** Also when the round is done and a row waits for one that the server refused. */
    @Test
    fun only_a_good_round_with_nothing_left_is_synced() = assertEquals(
        listOf(SyncPhase.Synced, SyncPhase.Syncing, SyncPhase.Syncing, SyncPhase.Syncing),
        phases(RoundResult.Done),
    )

    @Test
    fun what_will_be_tried_again_is_syncing() = listOf(null, RoundResult.TryLater, RoundResult.FullResyncNeeded).forEach { last ->
        assertEquals(List(4) { SyncPhase.Syncing }, phases(last), "$last")
    }

    @Test
    fun a_lost_connection_stays_visible_while_a_retry_runs() =
        assertEquals(List(4) { SyncPhase.Offline }, phases(RoundResult.Unreachable))

    @Test
    fun a_pause_stays_visible_with_its_reason() = SyncPause.entries.forEach { reason ->
        assertEquals(List(4) { SyncPhase.Paused(reason) }, phases(RoundResult.Paused(reason)))
    }
}
