package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.RowNames
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Settles the unsent changes that a deletion on another device takes along, and tells the teacher. It knows every tombstone of
 * the pull ([due] is its last page): children go before their parents, and would name themselves or a roster row otherwise.
 */
internal class DeletedElsewhere(private val transaction: SyncTransaction, due: List<DueRow>) {
    private val tombstones: Map<RowKey, RemoteContent.Tombstone> =
        due.mapNotNull { it.row.content as? RemoteContent.Tombstone }.associateBy { it.key }
    private val names = RowNames(transaction.localRows)

    /** The rows with a tombstone that is due now, pulled with the page or parked before. */
    val keys: Set<RowKey> = tombstones.keys

    /**
     * Ends the entries of [rows]. Call it in the savepoint of the deletion, before it or with it as [delete]: names and parents
     * can only be read while the rows are stored. Without lost work there is no notice. An entry that only repeats an old copy (#117)
     * goes too, or it would be sent as a deletion of the teacher.
     */
    suspend fun settle(rows: List<UnsentRow>, delete: suspend () -> Unit = {}) {
        val (lost, others) = rows.partition { it.isLostWork }
        val lostBySubject = lost.groupBy { subjectOf(it) }
        val notices = lostBySubject.keys.map { NewNotice.DeletedElsewhere(it, names.nameOf(it), names.evaluationNameOf(it)) }
        delete()
        others.forEach { transaction.changes.drop(it.key) }
        lostBySubject.forEach { (subject, changes) -> discard(changes, subject) }
        notices.forEach { transaction.notices.put(it, tombstones[it.subject]?.by) }
    }

    /** By the key as the notice stores it, because that is how the changes are counted. */
    private suspend fun discard(changes: List<UnsentRow>, subject: RowKey) {
        val cause = RowKeyCodec.encode(subject).getOrElse { error("The subject cannot be stored: $it") }
        changes.forEach { transaction.changes.settle(it.key, SyncableStatus.DISCARDED, error = cause) }
    }

    /** A damaged row names no parents. */
    private suspend fun subjectOf(row: UnsentRow): RowKey {
        val item = (row.version.row as? LocalRow.Present)?.item ?: return row.cause
        val rubricKey = (item as? SyncItem.CriterionGrade)?.let { transaction.localRows.rubricKeyOf(it) }
        return LostSubject.of(item, rubricKey, deleted = keys, cause = row.cause)
    }
}
