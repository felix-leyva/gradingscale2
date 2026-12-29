package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountStateRuleTest {
    private fun state(epoch: Long?, resync: Resync? = null) = SyncState(
        uid = "uid-1",
        deviceId = "device-1",
        accountEmail = null,
        epoch = epoch,
        nextSeq = 1,
        cursor = 0,
        isCapturing = true,
        isFirstSyncDone = false,
        installationId = null,
        resync = resync,
    )

    private val serverEpochs = listOf(null, 1L, 2L, 3L, 9L)

    private fun decisions(known: SyncState) = serverEpochs.map { AccountStateRule.decide(known, it) }

    /** Also a restored account is a first download for a device that never had it. */
    @Test
    fun a_device_that_knows_no_epoch_goes_on_with_any() {
        val neverSynced = listOf(state(epoch = null)) + ResyncReason.entries.map { state(epoch = null, Resync(it, epoch = null)) }
        neverSynced.forEach { known ->
            assertEquals(serverEpochs.map { AccountStateDecision.GoOn }, decisions(known), "${known.resync}")
        }
    }

    /** During a complete download it is the epoch that download began with. */
    @Test
    fun the_known_epoch_goes_on_a_higher_one_starts_again_and_a_lower_one_or_none_stops() {
        val expected = listOf(
            AccountStateDecision.Stop,
            AccountStateDecision.Stop,
            AccountStateDecision.GoOn,
            AccountStateDecision.DownloadAgain(3),
            AccountStateDecision.DownloadAgain(9),
        )
        val known = listOf(state(epoch = 2)) + ResyncReason.entries.map { state(epoch = null, Resync(it, epoch = 2)) }
        known.forEach { assertEquals(expected, decisions(it), "${it.resync}") }
    }
}
