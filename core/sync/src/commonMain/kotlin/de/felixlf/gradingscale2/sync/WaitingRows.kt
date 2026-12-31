package de.felixlf.gradingscale2.sync

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentMap

/**
 * Decides about the rows whose place is still missing after the last page. Each decision has a savepoint of its own: one that
 * SQLite refuses is undone, and the next pull finds it again.
 */
internal class WaitingRows private constructor(
    private val transaction: SyncTransaction,
    private val upserts: UpsertApplier,
    private val shelf: GradeShelf,
    entries: List<ParkedRow>,
    private val reader: WaitingRowReader,
) {
    private var parked: PersistentMap<RowKey, RemoteRow> =
        entries.map { RemoteRow.of(it) }.mapNotNull { row -> row.key?.let { it to row } }.toMap().toPersistentMap()

    /** Marked in this pass. The server still has them alive, but their children can go in the same batch. */
    private var deletedNow: PersistentSet<RowKey> = persistentSetOf()

    private val parentsReturn = ParentsReturn(transaction, reader)

    /** The only ones that wait for a place; all other rows are parked for a fault of their own. */
    private val waitingKeys = entries.filter { it.reason == ParkReason.MISSING_PARENT }.map { it.rowKey }.toSet()

    /**
     * Classes come back first, because their members would be taken for children of a deleted class, and with them the rubrics of
     * their evaluations. Then the evaluations that miss only a rubric, and the others parents first, so that a chain is done in
     * one pass.
     */
    suspend fun settle() {
        val evaluations = waiting(SyncCollectionType.Evaluations)
        parentsReturn.byMissingClass(returning()).forEach { (classKey, evaluations) -> repair { bringClassBack(classKey, evaluations) } }
        parentsReturn.byOnlyMissingRubric(returning()).values.forEach { evaluations -> repair { bringBack(evaluations) } }
        SyncCollectionType.entries.flatMap(::waiting).forEach { settle(it) }
        if (evaluations.isNotEmpty()) repair { parentsReturn.tellRubrics(evaluations) }
    }

    /** Asked again for the rubrics: an evaluation whose class was refused a moment ago still misses it, and waits. */
    private suspend fun returning(): List<WaitingRow> =
        waiting(SyncCollectionType.Evaluations).filter { actionFor(it) == WaitingRowAction.REVIVE_PARENTS }

    private suspend fun settle(row: WaitingRow) = when (actionFor(row)) {
        WaitingRowAction.WAIT -> Unit
        // It was refused a moment ago, and what belongs to the evaluation waits with it
        WaitingRowAction.REVIVE_PARENTS -> Unit
        WaitingRowAction.DELETE_ON_SERVER -> repair { deleteOnServer(row) }
        WaitingRowAction.SET_ASIDE -> repair {
            setAside(row.item as SyncItem.CriterionGrade, row.upsert.by)
            deleteOnServer(row)
        }
        WaitingRowAction.ADD_ROSTER_ROW -> repair {
            addRosterRow(row.item as SyncItem.CriterionGrade)
            takeOver(row)
        }
        WaitingRowAction.APPLY -> repair { takeOver(row) }
    }

    private fun waiting(collection: SyncCollectionType): List<WaitingRow> = parked.values
        .filter { it.rowKey in waitingKeys && it.key?.collection == collection }
        .mapNotNull { row -> (row.content as? RemoteContent.Upsert)?.let { WaitingRow(row, it) } }
        .sortedBy { it.remote.rowKey }

    private suspend fun actionFor(row: WaitingRow): WaitingRowAction =
        WaitingRowRule.decide(reader.situationOf(row, parked, deletedNow))

    /**
     * A refusal undoes [parked] too: the children of an evaluation that is missing in it would count as children of a dead
     * parent, and their tombstones would delete them on every device. [deletedNow] changes after the last write of a repair.
     */
    private suspend fun repair(block: suspend () -> Unit) {
        val before = parked
        transaction.savepoint { block() }.onNone { parked = before }
    }

    /** With the rosters of its evaluations, which name its members: later nobody would look for them. */
    private suspend fun bringClassBack(classKey: RowKey, evaluations: List<WaitingRow>) {
        bringBack(evaluations)
        val evaluationKeys = evaluations.map { it.key }.toSet()
        waiting(SyncCollectionType.RosterRows)
            .filter { row -> row.item.parents.any { it in evaluationKeys } && actionFor(row) == WaitingRowAction.APPLY }
            .forEach { takeOver(it) }
        parentsReturn.completeClass(classKey, evaluations)
    }

    private suspend fun bringBack(evaluations: List<WaitingRow>) {
        parentsReturn.bringBack(evaluations)
        evaluations.forEach { takeOver(it) }
    }

    /** With capture off, like any row of the page: it is the server's version. */
    private suspend fun takeOver(row: WaitingRow) {
        val due = DueRow(row.remote, entry = null, known = transaction.knownRows.find(row.key))
        upserts.apply(due, row.upsert).getOrElse { error("A row with a place still waits: $it") }
        release(row)
    }

    /** Without the row in `sync_row` there would be nothing to delete. Its content no longer matters. */
    private suspend fun deleteOnServer(row: WaitingRow) {
        transaction.knownRows.put(KnownRow(row.key, row.upsert.rev, isDeleted = false, hash = null, base = null))
        transaction.recorded { changes.mark(row.key) }
        release(row)
        deletedNow = deletedNow.adding(row.key)
    }

    private suspend fun release(row: WaitingRow) {
        transaction.parkedRows.remove(row.remote.rowKey)
        parked = parked.removing(row.key)
    }

    private suspend fun setAside(grade: SyncItem.CriterionGrade, deviceId: String) =
        shelf.put(checkNotNull(transaction.localRows.rubricKeyOf(grade)), listOf(grade), deviceId)

    /** As the app does it for a graded pupil who is no member any more. One whose membership is parked is a member. */
    private suspend fun addRosterRow(grade: SyncItem.CriterionGrade) {
        val evaluationKey = grade.parents.first { it.collection == SyncCollectionType.Evaluations }
        val evaluation = (transaction.localRows.read(evaluationKey) as LocalRow.Present).item as SyncItem.Evaluation
        val membership = SyncItem.ClassMember(evaluation.classId, grade.studentId, position = 0).key
        val rosterRow = SyncItem.RosterRow(
            evaluationId = grade.evaluationId,
            studentId = grade.studentId,
            position = transaction.relations.nextRosterPosition(grade.evaluationId),
            leftClass = transaction.localRows.read(membership) == LocalRow.Gone && parked[membership]?.isAlive != true,
        )
        transaction.rowWriter.write(rosterRow)
        transaction.recordChanged(listOf(rosterRow.key))
    }

    companion object {
        suspend fun of(transaction: SyncTransaction, upserts: UpsertApplier, shelf: GradeShelf) =
            WaitingRows(
                transaction,
                upserts,
                shelf,
                entries = transaction.parkedRows.all(),
                reader = WaitingRowReader(transaction, transaction.wantedParents()),
            )
    }
}
