package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** The lines 1, 3 and 5 of the merge table, for one page: it remembers which parents it found. */
internal class UpsertApplier(
    private val transaction: SyncTransaction,
    private val writer: ContentWriter,
    private val shelf: GradeShelf,
) {
    /** So that 200 grades of one student do not read the same evaluation 200 times. No upsert deletes a parent. */
    private val storedParents = mutableSetOf<RowKey>()
    private val unsentRows = UnsentRowKeeper(transaction, writer)

    /**
     * An unsent change of an old copy (#117) counts for nothing here, so the server's version wins, except over what this device
     * has sent itself.
     *
     * Call it in a savepoint. Left: nothing was written and the row waits. The rule goes first: a row deleted here is not
     * parked for a missing parent, or its tombstone would never be sent. What is known afterwards is the server's row, never a
     * merged one: that is what both devices agree on until the push is confirmed.
     */
    suspend fun apply(row: DueRow, upsert: RemoteContent.Upsert): Either<ParkReason, Unit> = either {
        val item = upsert.item
        val local = LocalVersion.read(transaction, item.key, row.known)
        val hash = ContentHash.of(item)
        val oldCopy = transaction.changes.oldCopy(item.key)
        if (oldCopy?.isVersionSent(upsert.rev, hash) == true) {
            // What was changed here since was based on it. One entry is enough for that
            if (transaction.changes.unsent(item.key) != null) transaction.changes.dropOldCopy(item.key)
        } else {
            when (RemoteRowRule.decide(isTombstone = false, isUnsent = local.isUnsent, isStored = local.isStored)) {
                RemoteRowAction.WRITE -> write(upsert, local, row.known)
                RemoteRowAction.KEEP_LOCAL -> {
                    // Else what was old when the copy was found would count as a change of today
                    val base = oldCopy?.base ?: row.known?.base
                    unsentRows.keep(base, local.change as RowChange.Upsert, upsert, hash).bind()
                }
                else -> if (item is SyncItem.CriterionGrade) keepLost(item, upsert.by)
            }
            if (oldCopy != null) transaction.changes.dropOldCopy(item.key)
        }
        transaction.knownRows.put(upsert.asKnown())
    }

    private suspend fun Raise<ParkReason>.write(upsert: RemoteContent.Upsert, local: LocalVersion, known: KnownRow?) {
        val item = upsert.item
        ensure(item.parents.all { isStored(it) }) { ParkReason.MISSING_PARENT }
        writer.write(item, upsert.by).bind()
        if (item is SyncItem.SchoolClass && !local.isStored) ClassReturn(transaction).forgetDeletedMembers(item.key)
        transaction.changes.drop(item.key)
        // A restored account can have rows that were deleted before: nobody uses them again
        val wasDeleted = !local.isStored && known?.isDeleted == true && !known.isFromBefore
        if (item is SyncItem.Rubric && wasDeleted) transaction.tellRubricIsBack(item.key, DeletedWhere.UNKNOWN, upsert.by)
    }

    /**
     * [grade] stays deleted here. If it went with its criterion, the teacher has not decided about this version, which the
     * tombstone is going to replace. A criterion that is still there was cleared on purpose.
     */
    private suspend fun keepLost(grade: SyncItem.CriterionGrade, deviceId: String) {
        val rubricKey = transaction.localRows.rubricKeyOf(grade) ?: return
        val leaves = transaction.localRows.read(rubricKey).leafCriterionIds ?: return
        if (grade.criterionId !in leaves && grade.owners.all { isStored(it) }) shelf.put(rubricKey, listOf(grade), deviceId)
    }

    private suspend fun isStored(parent: RowKey): Boolean {
        if (parent !in storedParents && transaction.localRows.read(parent) != LocalRow.Gone) storedParents += parent
        return parent in storedParents
    }
}
