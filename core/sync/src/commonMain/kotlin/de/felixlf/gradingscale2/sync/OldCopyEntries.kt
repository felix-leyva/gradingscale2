package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.OldCopyEntry
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The unsent changes of an old copy after a complete look at the account (#117). What the pages brought has won already, in
 * [UpsertApplier] and [TombstoneApplier]. So for the entries left here the server still has what the change was based on, or never
 * had the row.
 */
internal class OldCopyEntries(private val transaction: SyncTransaction) {
    /**
     * On the last page of every pull. An entry of a parked row stays: the server has a version that this app could not take over,
     * and as `PENDING` the old value would win over it later.
     */
    suspend fun settle() {
        val entries = transaction.changes.ofOldCopy()
        if (entries.isEmpty()) return
        val heldKeys = transaction.parkedRows.heldKeys()
        entries.filterNot { heldKeys.holds(it.key) }.forEach { settle(it) }
    }

    private suspend fun settle(entry: OldCopyEntry) {
        val row = transaction.localRows.read(entry.key)
        val change = RowChange.between(row, transaction.knownRows.find(entry.key))
        // If the teacher deleted it, its PENDING entry says so. Else it went with its parent, and ServerOrphans decides
        if (change == RowChange.Nothing || entry.isGoneSince(row)) {
            transaction.changes.dropOldCopy(entry.key)
        } else {
            transaction.changes.settleOldCopy(entry.key)
        }
    }
}
