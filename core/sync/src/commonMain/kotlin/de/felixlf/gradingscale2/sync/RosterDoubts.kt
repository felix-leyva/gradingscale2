package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** When [RosterRepair] must leave a pupil on a roster alone. */
internal class RosterDoubts private constructor(
    private val transaction: SyncTransaction,
    parked: List<RemoteRow>,
) {
    private val parkedKeys: Set<RowKey> = parked.mapNotNull { it.key }.toSet()
    private val deletedKeys: Set<RowKey> = parked.filterNot { it.isAlive }.mapNotNull { it.key }.toSet()

    /** The roster rows of grades that wait: the server has the grade, only this device could not take it over. */
    private val gradedRows: Set<RowKey> = parked.filter { it.isAlive }.mapNotNull { it.key }
        .filter { it.collection == SyncCollectionType.CriterionGrades }
        .map { SyncItem.RosterRow(it.components[0], it.components[1], position = 0, leftClass = false).key }
        .toSet()

    /**
     * [member] and [row] name the pair, whatever their content. A tombstone that waits for one of their parents is going to take
     * the row along, which would then look like a change that was taken from the teacher.
     */
    suspend fun isInDoubt(member: SyncItem.ClassMember, row: SyncItem.RosterRow): Boolean =
        member.key in parkedKeys || row.key in parkedKeys || row.key in gradedRows ||
            (member.parents + row.parents).any { it in deletedKeys } ||
            listOf(member.key, row.key).any { transaction.changes.unsent(it) == SyncableStatus.FAILED }

    suspend fun isTooEarly(member: SyncItem.ClassMember, row: SyncItem.RosterRow): Boolean =
        transaction.knownRows.find(row.key)?.isDeleted == true &&
            LocalVersion.read(transaction, member.key, transaction.knownRows.find(member.key)).isUnsent

    companion object {
        suspend fun of(transaction: SyncTransaction) =
            RosterDoubts(transaction, transaction.parkedRows.all().map { RemoteRow.of(it) })
    }
}
