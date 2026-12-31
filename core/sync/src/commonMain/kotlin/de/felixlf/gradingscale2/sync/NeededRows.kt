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
 * | class, rubric | it has an evaluation |
 * | member | its class is needed, and deleted in this pull or before: then this device is about to bring it back |
 * | roster row | it has a grade: taking a pupil out of a class never deletes grades |
 *
 * A rubric, a class and its members can also turn out to be needed later: [mayBeNeeded].
 *
 * Asked when the row is reached: evaluations that go in the same pull no longer count then. A row whose pupil or
 * evaluation is deleted in this pull is not needed. Marked first and deleted later, it would end as a false notice.
 */
internal class NeededRows(
    private val transaction: SyncTransaction,
    private val deletedInPull: Set<RowKey>,
) {
    private var wantedParents: Set<RowKey>? = null

    /** [item]: what is stored of [key], null if it is damaged. A damaged rubric is still the rubric of its evaluations. */
    suspend fun isNeeded(key: RowKey, item: SyncItem?): Boolean = when (item) {
        null -> key.collection == SyncCollectionType.Rubrics && transaction.rowWriter.isInUse(key)
        is SyncItem.SchoolClass, is SyncItem.Rubric -> transaction.rowWriter.isInUse(item.key)
        is SyncItem.ClassMember -> isMemberNeeded(item)
        is SyncItem.RosterRow -> item.parents.none { it in deletedInPull } && transaction.rowWriter.isInUse(item.key)
        else -> false
    }

    /**
     * Nothing stored needs [item], but an evaluation does that waits in `sync_parked`. The next pull may store it, and then the
     * class would be gone with the members that no roster names, and an unsent edit of the rubric with it. A roster row is not
     * asked for: its grade writes it again.
     */
    suspend fun mayBeNeeded(item: SyncItem): Boolean = when (item) {
        is SyncItem.SchoolClass, is SyncItem.Rubric -> isWanted(item.key)
        is SyncItem.ClassMember -> isMemberOfDeletedClass(item) { isWanted(it) }
        else -> false
    }

    private suspend fun isMemberNeeded(member: SyncItem.ClassMember): Boolean =
        isMemberOfDeletedClass(member) { transaction.rowWriter.isInUse(it) }

    private suspend fun isMemberOfDeletedClass(member: SyncItem.ClassMember, isKept: suspend (classKey: RowKey) -> Boolean): Boolean {
        val (classes, pupils) = member.parents.partition { it.collection == SyncCollectionType.Classes }
        return pupils.none { it in deletedInPull } && classes.all { isDeletedOnServer(it) && isKept(it) }
    }

    /** Read once: evaluations go before rubrics, members and classes, so they are settled at the first question. */
    private suspend fun isWanted(parentKey: RowKey): Boolean =
        parentKey in (wantedParents ?: transaction.wantedParents().also { wantedParents = it })

    private suspend fun isDeletedOnServer(classKey: RowKey): Boolean =
        classKey in deletedInPull || transaction.knownRows.find(classKey)?.isDeleted == true
}
