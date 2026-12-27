package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The lines 2, 4 and 6 of the merge table, for one page. [deletedInPage]: the rows the page has a tombstone for.
 *
 * Children that go with their parent keep their [KnownRow] alive with its old `rev`: that is what the server still has, and
 * #113 finds them by it. The unsent ones become `DISCARDED` with the row key of the parent as the cause. A row with a
 * tombstone of its own goes before its parent and names itself. The name and the device for the notice are known only in this
 * transaction, so #119 stores them here.
 */
internal class TombstoneApplier(
    private val transaction: SyncTransaction,
    private val deletedInPage: Set<RowKey>,
) {
    /** Call it in a savepoint. Left: nothing was written and the row waits. */
    suspend fun apply(row: DueRow, tombstone: RemoteContent.Tombstone): Either<ParkReason, Unit> = either {
        val key = tombstone.key
        val local = LocalVersion.read(transaction, key, row.known)
        when (RemoteRowRule.decide(isTombstone = true, isUnsent = local.isLostByDelete, isStored = local.isStored)) {
            RemoteRowAction.SETTLE -> transaction.changes.drop(key)
            else -> {
                ensure(!transaction.rowWriter.isInUse(key) && !isBelowKeptParent(local.row)) { ParkReason.IN_USE }
                delete(key, local, cause = row.row.rowKey)
            }
        }
        transaction.knownRows.put(KnownRow(key, tombstone.rev, isDeleted = true, hash = null, base = keptBase(row, tombstone)))
    }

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
     * they stay with it (#113). Asked when the child is reached, because evaluations and rubrics that go in the same page no
     * longer count. An evaluation is no such child: it is itself what keeps its class.
     */
    private suspend fun isBelowKeptParent(local: LocalRow): Boolean = local is LocalRow.Present &&
        local.item.key.collection in staysWithParent &&
        local.item.parents.any { it in deletedInPage && transaction.rowWriter.isInUse(it) }

    /** Nobody can fetch the content of a class again after its tombstone, and #113 needs it to bring the class back. */
    private fun keptBase(row: DueRow, tombstone: RemoteContent.Tombstone): String? =
        if (tombstone.key.collection == SyncCollectionType.Classes) {
            tombstone.keptItem?.let { SyncBase.of(it) } ?: row.known?.base
        } else {
            null
        }

    private companion object {
        val staysWithParent = setOf(SyncCollectionType.ClassMembers, SyncCollectionType.Grades)
    }
}
