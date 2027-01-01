package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck
import kotlinx.collections.immutable.persistentListOf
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

    private fun meta(epoch: Long?, ackSeq: Long? = null) = ServerMeta(
        epoch = epoch,
        lastWrite = null,
        ack = ackSeq?.let { SyncAck(seq = it, batch = "b", at = 1, epoch = 1) },
        devices = persistentListOf(),
        acceptedTerms = null,
    )

    private fun decisions(known: SyncState) = serverEpochs.map { AccountStateRule.decide(known, meta(it)) }

    /** Also a restored account is a first download for a device that never had it. */
    @Test
    fun a_device_that_knows_no_epoch_goes_on_with_any() {
        assertEquals(serverEpochs.map { AccountStateDecision.GoOn }, decisions(state(epoch = null)))
    }

    /** No page would ever come that ends it. With an epoch on the server it is a first download. */
    @Test
    fun an_old_copy_that_never_synced_has_nothing_to_download_from_an_account_without_an_epoch() =
        ResyncReason.entries.forEach { reason ->
            val expected = listOf(AccountStateDecision.NothingToDownload) + List(serverEpochs.size - 1) { AccountStateDecision.GoOn }
            assertEquals(expected, decisions(state(epoch = null, Resync(reason, epoch = null))), "$reason")
        }

    /** Whatever the epochs say: the copy knows too little to judge them. */
    @Test
    fun an_ack_ahead_of_the_database_goes_before_everything_else() {
        val known = listOf(state(epoch = null), state(epoch = 2), state(epoch = null, Resync(ResyncReason.OLD_COPY, epoch = null)))
        known.map { it.copy(nextSeq = 5) }.forEach { state ->
            serverEpochs.forEach { epoch ->
                val ahead = meta(epoch, ackSeq = 5)
                assertEquals(AccountStateDecision.OldCopy(ahead.ack!!), AccountStateRule.decide(state, ahead), "$state $epoch")
                val behind = meta(epoch, ackSeq = 4)
                assertEquals(AccountStateRule.decide(state, meta(epoch)), AccountStateRule.decide(state, behind), "$state $epoch")
            }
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
