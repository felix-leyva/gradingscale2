package de.felixlf.gradingscale2.network.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.SyncAck
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.assertEquals

/** One device of the account: numbers its batches as the worker will. */
class SyncTestDevice(val transport: SyncTransport, val deviceId: String) {
    private var seq = 0L

    fun batch(vararg rows: RowWrite, createsEpoch: Boolean = false, epoch: Long = 1, seq: Long = this.seq + 1): FrozenBatch {
        this.seq = maxOf(this.seq, seq)
        return SyncBatchEncoder.batch(deviceId, "$deviceId-$seq", seq, epoch, createsEpoch, rows.toList().toImmutableList())
    }

    /** Of [batch], or of the next number as if a batch with it had been given up. */
    fun burn(epoch: Long?, batch: FrozenBatch = batch(epoch = epoch ?: 1)): FrozenBatch = SyncBatchEncoder.burn(deviceId, batch, epoch)

    suspend fun commit(vararg rows: RowWrite, createsEpoch: Boolean = false): FrozenBatch {
        val batch = batch(*rows, createsEpoch = createsEpoch)
        assertEquals(PushOutcome.Committed, transport.push(batch))
        return batch
    }

    suspend fun ack(): SyncAck? = transport.meta().getOrElse { error("no meta: $it") }.ack
}

fun upsert(item: SyncItem, rev: Long = 1): RowWrite.Upsert =
    RowWrite.Upsert(SyncRowEncoder.encode(item).getOrElse { error("not encodable: $it") }, rev)

fun tombstone(item: SyncItem, rev: Long = 2): RowWrite.Tombstone = RowWrite.Tombstone(keyOf(item), item.key.collection, rev)

fun keyOf(item: SyncItem): String = RowKeyCodec.encode(item.key).getOrElse { error("no key: $it") }
