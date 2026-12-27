package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Which rows this device still needs although another one deleted them: that device did not know what hangs on them here.
 * [deletedInPull]: the rows with a tombstone that is due on the last page.
 *
 * | Row | Needed |
 * |---|---|
 * | class | it has an evaluation |
 * | member | its class is needed, and deleted in this pull or before: then this device is about to bring it back |
 * | roster row | it has a grade: taking a pupil out of a class never deletes grades |
 *
 * Asked when the row is reached: evaluations and rubrics that go in the same pull no longer count then. A row whose pupil or
 * evaluation is deleted in this pull is not needed. Marked first and deleted later, it would end as a false notice.
 */
internal class NeededRows(
    private val transaction: SyncTransaction,
    private val deletedInPull: Set<RowKey>,
) {
    suspend fun isNeeded(item: SyncItem): Boolean = when (item) {
        is SyncItem.SchoolClass -> transaction.rowWriter.isInUse(item.key)
        is SyncItem.ClassMember -> isMemberNeeded(item)
        is SyncItem.RosterRow -> item.parents.none { it in deletedInPull } && transaction.rowWriter.isInUse(item.key)
        else -> false
    }

    private suspend fun isMemberNeeded(member: SyncItem.ClassMember): Boolean {
        val (classes, pupils) = member.parents.partition { it.collection == SyncCollectionType.Classes }
        return pupils.none { it in deletedInPull } && classes.all { isDeletedOnServer(it) && transaction.rowWriter.isInUse(it) }
    }

    private suspend fun isDeletedOnServer(classKey: RowKey): Boolean =
        classKey in deletedInPull || transaction.knownRows.find(classKey)?.isDeleted == true
}
