package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class SqlOutbox(private val queries: SyncStoreQueries) : Outbox {
    override suspend fun batch(): FrozenBatch? = queries.selectBatch(::FrozenBatch).awaitAsOneOrNull()

    override suspend fun rows(batchId: String): ImmutableList<FrozenRow> {
        requireStored(batchId)
        return queries.selectFrozenRows(batchId).awaitAsList().map {
            FrozenRow(
                key = StoredRowKey(it.collection, it.k1, it.k2, it.k3).toRowKey(),
                rev = it.sent_rev ?: throw FailedTransaction("A frozen entry has no rev"),
                hash = it.sent_hash,
            )
        }.toImmutableList()
    }

    override suspend fun freeze(batch: FrozenBatch, rows: ImmutableList<FrozenRow>) {
        failTransactionUnless(storedId() == null) { "A batch is in flight" }
        queries.insertBatch(id = batch.id, seq = batch.seq, body = batch.body)
        rows.forEach { freeze(batch.id, it) }
    }

    override suspend fun mark(batchId: String, status: SyncableStatus) {
        failTransactionUnless(status in inFlight) { "$status is no state of a batch in flight" }
        requireStored(batchId)
        queries.setFrozenStatus(status = status.name, batchId = batchId)
    }

    override suspend fun release(batchId: String) {
        requireStored(batchId)
        queries.deleteFrozenEditedMeanwhile(batchId)
        queries.unfreeze(batchId)
        queries.deleteBatch(batchId)
    }

    override suspend fun clear(batchId: String) {
        requireStored(batchId)
        queries.deleteFrozen(batchId)
        queries.deleteBatch(batchId)
    }

    private suspend fun freeze(batchId: String, row: FrozenRow) {
        val stored = StoredRowKey.of(row.key)
        val frozenEntries = queries.freezePending(
            batchId = batchId,
            rev = row.rev,
            hash = row.hash,
            collection = stored.collection,
            k1 = stored.k1,
            k2 = stored.k2,
            k3 = stored.k3,
        )
        failTransactionUnless(frozenEntries == 1L) { "The row has no PENDING entry" }
    }

    private suspend fun requireStored(batchId: String) =
        failTransactionUnless(storedId() == batchId) { "Another batch is in flight, or none" }

    private suspend fun storedId(): String? = queries.selectBatchId().awaitAsOneOrNull()

    private companion object {
        val inFlight = setOf(SyncableStatus.SENDING, SyncableStatus.SENT, SyncableStatus.UNKNOWN)
    }
}
