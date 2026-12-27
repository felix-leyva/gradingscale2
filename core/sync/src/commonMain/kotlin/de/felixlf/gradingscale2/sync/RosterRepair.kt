package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.RosterDifference
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Makes the rosters follow their classes again, after the last page. Every device does the same, so no repair undoes that of
 * another one. Each row has a savepoint of its own: one that SQLite refuses is found again by the next pull.
 */
internal class RosterRepair(private val transaction: SyncTransaction) {
    /** Call it when classes, members and grades are settled. */
    suspend fun settle() {
        val differences = transaction.relations.rosterDifferences()
        if (differences.isEmpty()) return
        val doubts = RosterDoubts.of(transaction)
        differences.forEach { settle(it, doubts) }
    }

    private suspend fun settle(difference: RosterDifference, doubts: RosterDoubts) {
        val member = SyncItem.ClassMember(difference.classId, difference.studentId, position = 0)
        val row = SyncItem.RosterRow(difference.evaluationId, difference.studentId, position = 0, leftClass = false)
        when (RosterRule.decide(difference, doubts.isInDoubt(member, row), doubts.isTooEarly(member, row))) {
            RosterAction.NOTHING -> Unit
            RosterAction.ADD -> repair(row.key) {
                rowWriter.write(row.copy(position = relations.nextRosterPosition(row.evaluationId)))
            }
            RosterAction.REJOIN -> repair(row.key) { rowWriter.write(storedRow(row.key).copy(leftClass = false)) }
            RosterAction.LEAVE -> repair(row.key) { rowWriter.write(storedRow(row.key).copy(leftClass = true)) }
            RosterAction.REMOVE -> repair(row.key) { rowWriter.delete(row.key) }
        }
    }

    private suspend fun repair(key: RowKey, write: suspend SyncTransaction.() -> Unit) {
        transaction.savepoint {
            write()
            recordChanged(listOf(key))
        }
    }

    private suspend fun SyncTransaction.storedRow(key: RowKey): SyncItem.RosterRow =
        (localRows.read(key) as LocalRow.Present).item as SyncItem.RosterRow
}
