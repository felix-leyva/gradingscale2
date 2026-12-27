package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.flatten
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Builds the next batch and stores the exact request in one transaction, so that a resend is the same byte for byte (§4.1). */
internal class BatchFreezer(
    private val deviceId: String,
    private val store: OwnStore,
    private val builder: BatchBuilder,
    private val newId: () -> String,
) {
    /** [server] as it was just read. Null: nothing can be sent. */
    suspend fun freeze(server: ServerMeta): Either<PushResult, FrozenBatch?> = store.transaction { state ->
        when {
            outbox.batch() != null -> PushResult.TryLater.left()
            state.epoch != server.epoch -> PushResult.FullResyncNeeded.left()
            else -> freezeNext(state, server).right()
        }
    }.flatten()

    private suspend fun SyncTransaction.freezeNext(state: SyncState, server: ServerMeta): FrozenBatch? {
        val rows = builder.build(this)
        if (rows.isEmpty()) return null
        val batch = batchOf(rows, nextSeq(state, server), server.epoch)
        outbox.freeze(batch, rows.map { it.frozen }.toImmutableList())
        this.state.setNextSeq(batch.seq + 1)
        return batch
    }

    private fun batchOf(rows: ImmutableList<BatchRow>, seq: Long, epoch: Long?): FrozenBatch = SyncBatchEncoder.batch(
        deviceId = deviceId,
        id = newId(),
        seq = seq,
        epoch = epoch ?: FIRST_EPOCH,
        createsEpoch = epoch == null,
        rows = rows.map { it.write }.toImmutableList(),
    )

    /** The server takes only rising numbers, so a lost local counter must not make it refuse everything. */
    private fun nextSeq(state: SyncState, server: ServerMeta): Long = maxOf(state.nextSeq, (server.ack?.seq ?: 0) + 1)

    companion object {
        /** The only epoch a device may create; the server rules check it. */
        const val FIRST_EPOCH = 1L
    }
}
