package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableList

/**
 * Chooses what the next batch sends: upserts parent-first, then tombstones child-first, so that every batch is valid on its
 * own (§6.5). It reads the rows in this order and stops when the batch is full.
 */
internal class BatchBuilder(private val deviceId: String) {
    /**
     * Empty: nothing in [scope] can be sent. Rows that turn out to have nothing to send, or can never be sent, leave the
     * pending ones.
     */
    suspend fun build(transaction: SyncTransaction, scope: BatchScope = BatchScope()): ImmutableList<BatchRow> {
        val reader = PendingRowReader.of(transaction)
        val tombstones = mutableListOf<BatchRow>()
        var draft = BatchDraft(deviceId, scope.maxRows)
        for (key in transaction.changes.pending().filter(scope::includes).sortedBy(RowKey::collection)) {
            if (draft.isFull) return draft.rows
            when (val row = reader.read(key, draft.keys, scope.closedGroups)) {
                is PendingRow.Upsert -> draft = draft.plus(row.row) ?: return draft.rows
                is PendingRow.Tombstone -> tombstones += row.row
                PendingRow.Waits, PendingRow.Ended -> Unit
            }
        }
        // Not reversed: rows of one collection stay oldest first, so that refused ones can go to the end of the queue
        return withTombstones(draft, tombstones.sortedByDescending { it.frozen.key.collection })
    }

    private fun withTombstones(upserts: BatchDraft, childFirst: List<BatchRow>): ImmutableList<BatchRow> =
        childFirst.fold(upserts) { draft, row -> draft.plus(row) ?: return draft.rows }.rows
}
