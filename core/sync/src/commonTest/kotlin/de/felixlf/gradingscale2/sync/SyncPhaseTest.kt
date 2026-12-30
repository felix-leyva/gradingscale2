package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncPhaseTest {
    /** With nothing or one row waiting. */
    private fun phases(last: RoundResult?): List<SyncPhase> = listOf(0, 1).map { waiting -> syncPhaseOf(last, waiting) }

    /** Also when the round is done and a row waits for one that the server refused. */
    @Test
    fun only_a_good_round_with_nothing_left_is_synced() =
        assertEquals(listOf(SyncPhase.Synced, SyncPhase.Syncing), phases(RoundResult.Done))

    @Test
    fun what_will_be_tried_again_is_syncing() = listOf(null, RoundResult.TryLater, RoundResult.FullResyncNeeded).forEach { last ->
        assertEquals(List(2) { SyncPhase.Syncing }, phases(last), "$last")
    }

    @Test
    fun a_lost_connection_is_offline_whatever_waits() = assertEquals(List(2) { SyncPhase.Offline }, phases(RoundResult.Unreachable))

    @Test
    fun a_pause_is_shown_with_its_reason() = SyncPause.entries.forEach { reason ->
        assertEquals(List(2) { SyncPhase.Paused(reason) }, phases(RoundResult.Paused(reason)))
    }
}
