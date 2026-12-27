package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** This device's side of the merge table. Not a data class: [row] holds names. */
internal class LocalVersion private constructor(
    val row: LocalRow,
    /** A `PENDING` or `FAILED` entry, which alone does not mean that something changed. */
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
            return LocalVersion(row, hasEntry = transaction.changes.unsent(key) != null, change = RowChange.between(row, known))
        }
    }
}
