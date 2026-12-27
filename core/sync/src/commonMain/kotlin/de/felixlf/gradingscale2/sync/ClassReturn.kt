package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.RowNames
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The members of a class that was deleted and comes back, because an evaluation needs it. Those whose tombstones came with the
 * class stay with it; a pupil whose membership went before is known only from the rosters.
 */
internal class ClassReturn(private val transaction: SyncTransaction) {
    private val names = RowNames(transaction.localRows)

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
            .filterNot { heldKeys.holds(it.key) }
        members.forEach { transaction.rowWriter.write(it) }
        transaction.recordChanged(members.map { it.key })
    }

    /**
     * Sends the unchanged members of a class that stays once more. On other devices they went with the class, and a row that is
     * not written again never comes back there; one that is gets a `rev` which outdates their tombstone for it.
     */
    suspend fun sendMembersAgain(classKey: RowKey) {
        val heldKeys = transaction.parkedRows.heldKeys()
        val unchanged = transaction.relations.membersOf(classKey.components.first())
            .filterNot { heldKeys.holds(it) }
            .mapNotNull { transaction.knownRows.find(it) }
            .filter { RowChange.between(transaction.localRows.read(it.key), it) == RowChange.Nothing }
        // Without its hash the server's version counts as another one
        unchanged.forEach { transaction.knownRows.put(KnownRow(it.key, it.rev, isDeleted = false, hash = null, base = null)) }
        transaction.recordChanged(unchanged.map { it.key })
    }

    /**
     * Call it when the class [classKey], which is not stored here, comes back from the server. An unsent deletion of one of its
     * members is then left from the deletion of the class: while the class was gone, nobody could take a pupil out of it.
     */
    suspend fun forgetDeletedMembers(classKey: RowKey) = transaction.changes.pending()
        .filter { it.collection == SyncCollectionType.ClassMembers && it.components.first() == classKey.components.first() }
        .forEach { transaction.changes.drop(it) }

    /**
     * Call it in the savepoint of the class, when its evaluations are stored: the first one of the list says why it is back.
     * [deviceOf] an evaluation is the other device, whichever of the two had deleted the class. Without a name there is no
     * notice: throwing would undo the return of the class.
     */
    suspend fun tell(classKey: RowKey, wasDeletedHere: Boolean, deviceOf: (evaluationKey: RowKey) -> String?) {
        val evaluationKey = transaction.relations.evaluationsOf(classKey.components.first()).firstOrNull() ?: return
        val notice = NewNotice.ClassIsBack(
            subject = classKey,
            className = names.nameOf(classKey) ?: return,
            evaluationName = names.nameOf(evaluationKey) ?: return,
            wasDeletedHere = wasDeletedHere,
        )
        transaction.notices.put(notice, deviceOf(evaluationKey))
    }
}
