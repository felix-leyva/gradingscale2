package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck
import kotlin.test.Test
import kotlin.test.assertEquals

class AckVerdictTest {
    private val batch = FrozenBatch(id = "b", seq = 5, body = "{}")

    private fun ack(seq: Long, batch: String?) = SyncAck(seq = seq, batch = batch, at = 1, epoch = 1)

    @Test
    fun beside_an_open_batch_number_and_name_count() {
        val expected = listOf(
            null to AckVerdict.OPEN,
            ack(4, "a") to AckVerdict.OPEN,
            ack(4, "b") to AckVerdict.OPEN,
            ack(4, "burn-b") to AckVerdict.OPEN,
            ack(5, "b") to AckVerdict.ARRIVED,
            ack(5, "burn-b") to AckVerdict.SPENT,
            ack(5, "burn-a") to AckVerdict.OLD_COPY,
            ack(5, "a") to AckVerdict.OLD_COPY,
            ack(5, null) to AckVerdict.OLD_COPY,
            ack(6, "b") to AckVerdict.OLD_COPY,
            ack(6, "burn-b") to AckVerdict.OLD_COPY,
            ack(9, null) to AckVerdict.OLD_COPY,
        )
        assertEquals(expected.map { it.second }, expected.map { AckVerdict.of(it.first, batch) })
        expected.forEach { (ack, verdict) ->
            if (ack != null) assertEquals(verdict == AckVerdict.OLD_COPY, AckVerdict.isStillOldCopy(ack, batch, nextSeq = 6), "$ack")
        }
    }

    /** The next number is one that no copy may have used. */
    @Test
    fun without_a_batch_the_next_number_is_the_limit() {
        val seqs = listOf(4L, 5L, 6L)
        assertEquals(listOf(false, true, true), seqs.map { AckVerdict.isOldCopy(ack(it, "b"), nextSeq = 5) })
        assertEquals(listOf(false, true, true), seqs.map { AckVerdict.isStillOldCopy(ack(it, "b"), batch = null, nextSeq = 5) })
        assertEquals(false, AckVerdict.isOldCopy(ack = null, nextSeq = 1))
    }
}
