package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.PullPage

/** `sync_parked` for one page: which rows of it are worth another try, and what goes there. */
internal class RowParking(
    private val transaction: SyncTransaction,
    private val appVersion: String,
    private val isLastPage: Boolean,
) {
    /** The rows of [page] and the parked ones that this device has not taken over yet, each key once. */
    suspend fun dueRows(page: PullPage): List<DueRow> {
        val entries = transaction.parkedRows.all().associateBy { it.rowKey }
        val pulled = (page.rows.map { RemoteRow.of(it) } + page.unreadable.map { RemoteRow.of(it) }).associateBy { it.rowKey }
        return (entries.keys + pulled.keys)
            .mapNotNull { rowKey -> versionToTry(pulled[rowKey], entries[rowKey]) }
            .mapNotNull { row -> dueRow(row, entries[row.rowKey]) }
    }

    /** One entry per row: it replaces an older one. Writes nothing if the same row waits for the same reason. */
    suspend fun park(due: DueRow, reason: ParkReason): RowResult {
        val row = due.row
        val parked = ParkedRow(row.rowKey, row.rev, row.source.toString(), reason, appVersion)
        transaction.parkedRows.park(parked)
        return RowResult(
            collection = collectionOf(row),
            isNews = due.entry == null || due.entry.rev != parked.rev || due.entry.source != parked.source,
            // To wait for the last page is no fault, so diagnostics do not hear of it.
            newlyParkedAs = reason.takeIf { it != due.entry?.reason && it != ParkReason.IN_USE },
        )
    }

    /** The higher `rev` counts. If nobody can compare, the pulled row does: the server sends its current version. */
    private fun versionToTry(pulled: RemoteRow?, entry: ParkedRow?): RemoteRow? {
        val parked = entry?.let { RemoteRow.of(it) } ?: return pulled
        val isPulledOlder = pulled == null || (pulled.rev != null && parked.rev != null && parked.rev > pulled.rev)
        return if (isPulledOlder) parked.takeIf { isWorthAnotherTry(entry) } else pulled
    }

    /**
     * An unreadable row needs another app version, and one that waits for the last page needs that page. For all others the
     * cause may be local: a parent that comes back, a row that goes, a full disk. [KnownRevisionRule] sorts out the
     * `NEWER_SCHEMA` rows that were taken over.
     */
    private fun isWorthAnotherTry(entry: ParkedRow): Boolean = when (entry.reason) {
        ParkReason.UNDECODABLE -> entry.appVersion != appVersion
        ParkReason.IN_USE -> isLastPage
        else -> true
    }

    private suspend fun dueRow(row: RemoteRow, entry: ParkedRow?): DueRow? {
        val known = row.key?.let { transaction.knownRows.find(it) }
        val tombstone = row.content as? RemoteContent.Tombstone
        val check = KnownRevisionRule.check(row.rev, known?.rev, entry?.reason, row.isNewerSchema, isTombstone = tombstone != null)
        return when (check) {
            RevisionCheck.DUE -> DueRow(row, entry, known)
            RevisionCheck.KNOWN -> null
            RevisionCheck.OUTDATED -> null.also { entry?.let { transaction.parkedRows.remove(it.rowKey) } }
            RevisionCheck.DELETED_BEFORE -> null.also {
                // Now with the fields of a class that the old app version could not read.
                if (tombstone != null) transaction.knownRows.put(tombstone.asKnown(before = known))
                entry?.let { transaction.parkedRows.remove(it.rowKey) }
            }
        }
    }

    companion object {
        /** An unknown key is not passed on: nobody knows what it holds. */
        fun collectionOf(row: RemoteRow): String = row.key?.collection?.wireName ?: "unknown"
    }
}
