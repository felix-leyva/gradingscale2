package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The last page of a complete download (#117): what this device still has although the account has not, not even as deleted. The
 * only place where the absence of a row deletes anything, so whatever is in doubt stays and is sent again.
 */
internal class ResyncEnd(private val transaction: SyncTransaction) {
    /**
     * The rows to delete with the page, as if they had a tombstone. Ask before the page is applied; [due] are its rows and those
     * that waited for it. Missing is a row that the server once had, that no page brought and that is not parked: revision 0
     * alone never says so. It goes only if it is stored exactly as the server had it.
     */
    suspend fun missingRows(due: List<DueRow>): List<DueRow> {
        val dueKeys = due.mapNotNull { it.row.key }.toSet()
        val oldCopies = oldCopyKeys()
        return notTakenOver()
            .filter { !it.isDeleted && it.key !in dueKeys && it.key !in oldCopies && isClean(it) }
            .mapNotNull(::asDeleted)
    }

    private fun asDeleted(known: KnownRow): DueRow? = RowKeyCodec.encode(known.key).getOrNull()
        ?.let { rowKey -> DueRow.missing(RemoteRow.missing(rowKey, known.key), known) }

    /**
     * Call it after the rows of the page and [OldCopyEntries], and before the repairs. What is known from before says nothing
     * about the account any more, except for a parked row: the server has that one, and an unsent change of it needs its base. A
     * stored row that nobody knows is sent: it had an unsent change, its deletion was refused or something here needs it.
     * Without that it would be on this device only, for ever. A refused change is tried again if its row was forgotten here: the
     * refusal was about a server that had the row, and its children wait for it. An unsent deletion of a row that the server has
     * not either is no change any more, and [UnchangedRows] drops it; one that was refused before stays `FAILED`.
     */
    suspend fun settle() {
        val forgotten = notTakenOver().map { it.key }.toSet()
        forgotten.forEach { transaction.knownRows.remove(it) }
        val unknown = unknownRows().filter {
            when (transaction.changes.unsent(it)) {
                null -> true
                SyncableStatus.FAILED -> it in forgotten
                else -> false
            }
        }
        if (unknown.isNotEmpty()) transaction.recorded { unknown.forEach { changes.mark(it) } }
    }

    private suspend fun notTakenOver(): List<KnownRow> {
        val heldKeys = transaction.parkedRows.heldKeys()
        return transaction.knownRows.withoutRevision().filterNot { heldKeys.holds(it.key) }
    }

    /** Not by its entry alone: without one, a difference means that something here was not recorded. */
    private suspend fun isClean(known: KnownRow): Boolean =
        RowChange.between(transaction.localRows.read(known.key), known) == RowChange.Nothing

    private suspend fun unknownRows(): List<RowKey> {
        val heldKeys = transaction.parkedRows.heldKeys()
        val oldCopies = oldCopyKeys()
        return SyncCollectionType.entries.flatMap { transaction.localData.keys(it) }
            .filter { transaction.knownRows.find(it) == null }
            .filterNot { it in oldCopies || heldKeys.holds(it) }
    }

    /** They are unsent changes too, and somebody else decides about them. */
    private suspend fun oldCopyKeys(): Set<RowKey> = transaction.changes.ofOldCopy().map { it.key }.toSet()
}
