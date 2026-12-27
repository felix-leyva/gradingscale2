package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The members of a class that was deleted elsewhere and stays, because an evaluation needs it. Those whose tombstones came
 * with the class stay with it; a pupil whose membership went before is known only from the rosters.
 */
internal class ClassReturn(private val transaction: SyncTransaction) {
    /**
     * Call it in the savepoint of the class, after evaluations and pupils that are deleted in the same pull have gone. A pupil
     * who left the class does not come back to it, and one whose membership is parked waits for that row.
     */
    suspend fun completeMembers(classKey: RowKey) {
        val classId = classKey.components.first()
        val heldKeys = transaction.parkedRows.heldKeys()
        val nextPosition = transaction.relations.nextMemberPosition(classId)
        val members = transaction.relations.studentsMissingInClass(classId)
            .mapIndexed { index, studentId -> SyncItem.ClassMember(classId, studentId, position = nextPosition + index) }
            .filterNot { isHeld(it.key, heldKeys) }
        members.forEach { transaction.rowWriter.write(it) }
        transaction.recordChanged(members.map { it.key })
    }

    private fun isHeld(key: RowKey, heldKeys: Set<String>): Boolean =
        SyncRowEncoder.encodeKey(key).fold(ifLeft = { false }, ifRight = { it in heldKeys })
}
