package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.ImmutableList

/**
 * `sync_batch` with its frozen entries, at most one batch. A caller acts on an answer that belongs to one batch, and
 * another worker may have replaced it since: every call names the batch and fails the transaction if it is not the stored one.
 */
interface Outbox {
    suspend fun batch(): FrozenBatch?

    /** In the order in which they were frozen. */
    suspend fun rows(batchId: String): ImmutableList<FrozenRow>

    /**
     * Stores [batch]; the `PENDING` entries of [rows] become `SENDING`. Fails the transaction if a batch exists or a row
     * has no `PENDING` entry.
     */
    suspend fun freeze(batch: FrozenBatch, rows: ImmutableList<FrozenRow>)

    /** What is known about the way of the batch: `SENDING`, `SENT` or `UNKNOWN`. Another [status] fails the transaction. */
    suspend fun mark(batchId: String, status: SyncableStatus)

    /**
     * Takes the batch back: its entries are `PENDING` again. An entry whose row was edited meanwhile is deleted instead,
     * because the edit has its own entry and the unique index allows one.
     */
    suspend fun release(batchId: String)

    /** Removes the batch and its entries: they arrived. */
    suspend fun clear(batchId: String)
}
