package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** This device's side of the merge table. Not a data class: [row] holds names. */
internal class LocalVersion private constructor(
    val row: LocalRow,
    /**
     * A `PENDING` or `FAILED` entry, which alone does not mean that something changed. Not one that only repeats an old copy (#117):
     * some saves mark a row without a change, and an old value would then win as if it was new.
     */
    val hasEntry: Boolean,
    val change: RowChange,
) {
    /** A damaged row counts, or a tombstone would leave it behind. */
    val isStored: Boolean = row != LocalRow.Gone

    /** A change the server does not know. A damaged row is none: the server's copy repairs it. */
    val isUnsent: Boolean = hasEntry && (change is RowChange.Upsert || change == RowChange.Delete)

    /** What a deletion takes from the teacher. A damaged row may have been their work. */
    val isLostByDelete: Boolean = isUnsent || (hasEntry && change == RowChange.Damaged)

    companion object {
        suspend fun read(transaction: SyncTransaction, key: RowKey, known: KnownRow?): LocalVersion {
            val row = transaction.localRows.read(key)
            return LocalVersion(row, hasEntry = transaction.hasNewEntry(key, row), change = RowChange.between(row, known))
        }

        private suspend fun SyncTransaction.hasNewEntry(key: RowKey, row: LocalRow): Boolean {
            if (changes.unsent(key) == null) return false
            val oldCopy = changes.oldCopy(key) ?: return true
            return oldCopy.hash != (row as? LocalRow.Present)?.let { ContentHash.of(it.item) }
        }
    }
}
