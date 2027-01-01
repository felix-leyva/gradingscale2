package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableList

/**
 * Grades that go because a pulled rubric no longer has their criterion, or a pulled evaluation has another rubric.
 * [due] is the last page of the pull with everything that waited for it, so that it tells which of them the other device knew.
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
    private val deletedElsewhere: DeletedElsewhere,
) {
    private val dueKeys: Set<RowKey> = due.mapNotNull { it.row.key }.toSet()

    /**
     * Call it before the write that deletes [grades], in the same savepoint. [rubricKey]: the stored rubric that has their
     * criteria. [deviceId] wrote the server's version of the rubric, or of the evaluation that leaves it.
     */
    suspend fun settle(rubricKey: RowKey, grades: ImmutableList<SyncItem.CriterionGrade>, deviceId: String) {
        if (grades.isEmpty()) return
        shelf.rememberNames(rubricKey)
        val (ownerless, withOwner) = grades.partition { deletedOwnerOf(it) != null }
        deletedElsewhere.settle(ownerless.map { UnsentRow(it.key, versionOf(it), cause = checkNotNull(deletedOwnerOf(it))) })
        val unreadableKeys = unreadableKeys()
        val toSetAside = withOwner.filter { versionOf(it).isUnsent || (it.key !in dueKeys && it.key !in unreadableKeys) }
        withOwner.forEach { transaction.changes.drop(it.key) }
        setAside(rubricKey, toSetAside, deviceId)
    }

    private suspend fun versionOf(grade: SyncItem.CriterionGrade): LocalVersion =
        LocalVersion.read(transaction, grade.key, transaction.knownRows.find(grade.key))

    private fun deletedOwnerOf(grade: SyncItem.CriterionGrade): RowKey? = grade.owners.firstOrNull { it in deletedElsewhere.keys }

    private suspend fun setAside(rubricKey: RowKey, grades: List<SyncItem.CriterionGrade>, deviceId: String) {
        if (grades.isEmpty()) return
        shelf.put(rubricKey, grades, deviceId)
        val onServer = grades.map { it.key }.filter { transaction.knownRows.find(it)?.isDeleted == false }
        transaction.recorded { onServer.forEach { changes.mark(it) } }
    }

    /** The server has another version of these rows, and no page brings it again before the next app version. */
    private suspend fun unreadableKeys(): Set<RowKey> = transaction.parkedRows.all()
        .filter { it.reason == ParkReason.UNDECODABLE }
        .mapNotNull { RowKeyCodec.decode(it.rowKey).getOrNull() }
        .toSet()
}
