package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** Turns pending keys into rows to send, one at a time, and ends those with nothing to send. For one transaction only. */
internal class PendingRowReader private constructor(
    private val transaction: SyncTransaction,
    private val heldKeys: Set<String>,
    private val parents: LivingParents,
    private val gradePlaces: GradePlaces,
) {
    /** A row of [closedGroups] waits for the next run. */
    suspend fun read(key: RowKey, inBatch: Set<RowKey>, closedGroups: Set<RowGroup>): PendingRow {
        val known = transaction.knownRows.find(key)
        val row = transaction.localRows.read(key)
        val change = RowChange.between(row, known)
        if (change == RowChange.Nothing) return if (isDeletionOfOldCopy(key, row)) PendingRow.Waits else drop(key)
        val rowKey = SyncRowEncoder.encodeKey(key).getOrElse { return fail(key, it.name) }
        if (rowKey in heldKeys || RowGroup(key.collection, change == RowChange.Delete) in closedGroups) return PendingRow.Waits
        val rev = known.nextRev()
        return when (change) {
            is RowChange.Upsert -> upsert(change, rev, inBatch)
            RowChange.Delete -> PendingRow.Tombstone(tombstone(key, rowKey, rev, known))
            RowChange.Damaged -> fail(key, DAMAGED)
            RowChange.Nothing -> drop(key)
        }
    }

    /** As in [UnchangedRows]: the server can have the row (#117), and its version may still be one that this app cannot take over. */
    private suspend fun isDeletionOfOldCopy(key: RowKey, row: LocalRow): Boolean =
        transaction.changes.oldCopy(key)?.isGoneSince(row) == true

    private suspend fun upsert(change: RowChange.Upsert, rev: Long, inBatch: Set<RowKey>): PendingRow {
        val item = change.item
        if (!parents.areAlive(item.parents, inBatch)) return PendingRow.Waits
        if (item is SyncItem.CriterionGrade && !gradePlaces.hasPlace(item, inBatch)) return PendingRow.Waits
        val row = SyncRowEncoder.encode(item).getOrElse { return fail(item.key, it.name) }
        return PendingRow.Upsert(BatchRow(FrozenRow(item.key, rev, change.hash), RowWrite.Upsert(row, rev)))
    }

    /**
     * The local row is gone, so the content that stays on the server comes from what was last synced. Only what [SyncBase] can
     * read: the server refuses a damaged one, and with it the deletion.
     */
    private fun tombstone(key: RowKey, rowKey: String, rev: Long, known: KnownRow?): BatchRow {
        val keptContent = known?.base?.takeIf { SyncBase.read(key, it).isRight() }?.let(SyncBase::content)
        return BatchRow(FrozenRow(key, rev, hash = null), RowWrite.Tombstone(rowKey, key.collection, rev, keptContent))
    }

    private suspend fun drop(key: RowKey): PendingRow {
        transaction.changes.drop(key)
        return PendingRow.Ended
    }

    private suspend fun fail(key: RowKey, code: String): PendingRow {
        transaction.changes.settle(key, SyncableStatus.FAILED, code)
        return PendingRow.Ended
    }

    companion object {
        /** Stored beside the names of `EncodeProblem`: never rename it. */
        const val DAMAGED = "DAMAGED"

        suspend fun of(transaction: SyncTransaction) = PendingRowReader(
            transaction = transaction,
            heldKeys = transaction.parkedRows.heldKeys(),
            parents = LivingParents(transaction.knownRows, transaction.parkedRows.heldTombstoneKeys()),
            gradePlaces = GradePlaces(transaction),
        )
    }
}
