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
    private val hasEntry: Boolean,
    val change: RowChange,
    /** Deleted here since an old copy was found (#117). [change] can be `Nothing` then: only the download tells that the server has it. */
    isDeletedSince: Boolean,
) {
    /** A damaged row counts, or a tombstone would leave it behind. */
    val isStored: Boolean = row != LocalRow.Gone

    /** A change the server does not know. A damaged row is none: the server's copy repairs it. */
    val isUnsent: Boolean = hasEntry && (change is RowChange.Upsert || change == RowChange.Delete || isDeletedSince)

    /** What a deletion takes from the teacher. A damaged row may have been their work. */
    val isLostByDelete: Boolean = isUnsent || (hasEntry && change == RowChange.Damaged)

    companion object {
        suspend fun read(transaction: SyncTransaction, key: RowKey, known: KnownRow?): LocalVersion {
            val row = transaction.localRows.read(key)
            val isMarked = transaction.changes.unsent(key) != null
            val oldCopy = if (isMarked) transaction.changes.oldCopy(key) else null
            return LocalVersion(
                row = row,
                hasEntry = isMarked && (oldCopy == null || oldCopy.hash != hashOf(row)),
                change = RowChange.between(row, known),
                isDeletedSince = oldCopy?.isGoneSince(row) == true,
            )
        }

        private fun hashOf(row: LocalRow): String? = (row as? LocalRow.Present)?.let { ContentHash.of(it.item) }
    }
}
