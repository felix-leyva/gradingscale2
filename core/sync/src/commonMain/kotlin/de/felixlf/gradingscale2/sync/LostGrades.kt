package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableList

/**
 * Grades that go because a pulled rubric no longer has their criterion. [due] is the last page of the pull with everything
 * that waited for it, so that it tells which of them the other device knew.
 *
 * | Grade here | Set aside | Its entry afterwards |
 * |---|---|---|
 * | its evaluation or pupil is deleted in this pull | no | as for any child that goes with its parent |
 * | unsent | yes | a tombstone, if the server has the row |
 * | clean, the server has news of it | no: it was deleted there, or its newer version is parked | none |
 * | clean, no news | yes: the other device did not know it | a tombstone, or nobody would ever remove the row |
 */
internal class LostGrades(
    private val transaction: SyncTransaction,
    due: List<DueRow>,
    private val shelf: GradeShelf,
) {
    private val dueKeys: Set<RowKey> = due.mapNotNull { it.row.key }.toSet()

    /** With the row key as the server has it, which names the cause of a discarded change. */
    private val deletedRows: Map<RowKey, String> = due
        .mapNotNull { row -> (row.row.content as? RemoteContent.Tombstone)?.let { it.key to row.row.rowKey } }
        .toMap()

    /** Call it before the rubric [rubricKey] is written and in the same savepoint; the write deletes [grades]. */
    suspend fun settle(rubricKey: RowKey, grades: ImmutableList<SyncItem.CriterionGrade>) {
        if (grades.isEmpty()) return
        shelf.rememberNames(rubricKey)
        val unreadableKeys = unreadableKeys()
        val toSetAside = grades.filter { settleAlone(it, hasNews = it.key in dueKeys || it.key in unreadableKeys) }
        setAside(rubricKey, toSetAside)
    }

    /** Ends the entry of [grade]. True if the grade has to be set aside. */
    private suspend fun settleAlone(grade: SyncItem.CriterionGrade, hasNews: Boolean): Boolean {
        val isUnsent = LocalVersion.read(transaction, grade.key, transaction.knownRows.find(grade.key)).isUnsent
        val owner = grade.owners.firstNotNullOfOrNull { deletedRows[it] }
        if (isUnsent && owner != null) {
            transaction.changes.settle(grade.key, SyncableStatus.DISCARDED, error = deletedRows[grade.key] ?: owner)
        } else {
            transaction.changes.drop(grade.key)
        }
        return owner == null && (isUnsent || !hasNews)
    }

    private suspend fun setAside(rubricKey: RowKey, grades: List<SyncItem.CriterionGrade>) {
        if (grades.isEmpty()) return
        shelf.put(rubricKey, grades)
        val onServer = grades.map { it.key }.filter { transaction.knownRows.find(it)?.isDeleted == false }
        transaction.recorded { onServer.forEach { changes.mark(it) } }
    }

    /** The server has another version of these rows, and no page brings it again before the next app version. */
    private suspend fun unreadableKeys(): Set<RowKey> = transaction.parkedRows.all()
        .filter { it.reason == ParkReason.UNDECODABLE }
        .mapNotNull { RowKeyCodec.decode(it.rowKey).getOrNull() }
        .toSet()
}
