package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The lines 2, 4 and 6 of the merge table, for one page. [deletedInPage]: the rows with a tombstone that is due
 * now, pulled with the page or parked before.
 *
 * Before the last page of a pull the tombstone of a stored row waits as [ParkReason.IN_USE]. So the upserts of all pages come
 * before the first deletion, and a parent goes in one transaction with its children, although its tombstone may be pages away
 * from theirs. A row that is not stored has nothing to wait for.
 *
 * Children that go with their parent keep their [KnownRow] alive with its old `rev`: that is what the server still has, and
 * #113 finds them by it. The unsent ones become `DISCARDED` with the row key of the parent as the cause. A row with a
 * tombstone of its own goes before its parent and names itself. The name and the device for the notice are known only in this
 * transaction, so #119 stores them here.
 */
internal class TombstoneApplier(
    private val transaction: SyncTransaction,
    private val deletedInPage: Set<RowKey>,
    private val isLastPage: Boolean,
) {
    /** Call it in a savepoint. Left: nothing was written and the row waits. */
    suspend fun apply(row: DueRow, tombstone: RemoteContent.Tombstone): Either<ParkReason, Unit> = either {
        val key = tombstone.key
        val local = LocalVersion.read(transaction, key, row.known)
        when (RemoteRowRule.decide(isTombstone = true, isUnsent = local.isLostByDelete, isStored = local.isStored)) {
            RemoteRowAction.SETTLE -> transaction.changes.drop(key)
            else -> {
                ensure(!hasToWait(key, local)) { ParkReason.IN_USE }
                delete(key, local, cause = row.row.rowKey)
            }
        }
        transaction.knownRows.put(tombstone.asKnown(before = row.known))
    }

    private suspend fun hasToWait(key: RowKey, local: LocalVersion): Boolean =
        local.isStored && (!isLastPage || transaction.rowWriter.isInUse(key) || isBelowKeptParent(local.row))

    /** The entries come after the delete, and which of them are real is asked before it, while the rows can be compared. */
    private suspend fun delete(key: RowKey, local: LocalVersion, cause: String) {
        val children = transaction.rowWriter.unsentBelow(key).map { child ->
            UnsentRow(child, LocalVersion.read(transaction, child, transaction.knownRows.find(child)))
        }
        transaction.rowWriter.delete(key)
        (children + UnsentRow(key, local)).filter { it.version.hasEntry }.forEach { end(it, cause) }
    }

    private suspend fun end(row: UnsentRow, cause: String) = if (row.version.isLostByDelete) {
        transaction.changes.settle(row.key, SyncableStatus.DISCARDED, error = cause)
    } else {
        transaction.changes.drop(row.key)
    }

    /**
     * The members of a class, or the grades of a scale, that is deleted on the server and stays here because it is in use:
     * they stay with it (#113). Asked when the child is reached, because evaluations and rubrics that go in the same pull no
     * longer count. An evaluation is no such child: it is itself what keeps its class.
     */
    private suspend fun isBelowKeptParent(local: LocalRow): Boolean = local is LocalRow.Present &&
        local.item.key.collection in staysWithParent &&
        local.item.parents.any { it in deletedInPage && transaction.rowWriter.isInUse(it) }

    private companion object {
        val staysWithParent = setOf(SyncCollectionType.ClassMembers, SyncCollectionType.Grades)
    }
}
