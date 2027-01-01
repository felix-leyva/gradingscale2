package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The lines 2, 4 and 6 of the merge table, for one page.
 *
 * Before the last page of a pull the tombstone of a stored row waits as [ParkReason.IN_USE]. So the upserts of all pages come
 * before the first deletion, and a parent goes in one transaction with its children, although its tombstone may be pages away
 * from theirs. A row that is not stored has nothing to wait for.
 *
 * A row of [NeededRows] stays. It is known as deleted then, so [RowChange] sends it again, and the repeated tombstone of the
 * next pull is skipped. [RubricReturn] first gives a rubric the content that its tombstone carries. A row that only an
 * evaluation in `sync_parked` needs waits for the next pull. A scale goes, but
 * [ScaleLevelsKeeper] keeps its levels.
 *
 * A row of [madeAgain] stays too, see [madeAgainKeys].
 *
 * The unsent change of an old copy (#117) does not count: its row goes without a notice, and [OldCopyEntries] drops the entry.
 *
 * Children that go with their parent keep their [KnownRow] alive with its old `rev`: that is what the server still has, and
 * [ServerOrphans] finds them by it. The unsent ones end in [DeletedElsewhere]. A row with a tombstone of its own goes before its
 * parent, except for the grades of a scale.
 */
internal class TombstoneApplier(
    private val transaction: SyncTransaction,
    private val deletedElsewhere: DeletedElsewhere,
    upserts: UpsertApplier,
    arrivals: RubricArrivalWatch,
    private val isLastPage: Boolean,
    private val madeAgain: Set<RowKey>,
) {
    private val deletedInPage: Set<RowKey> = deletedElsewhere.keys
    private val neededRows = NeededRows(transaction, deletedInPage)
    private val scaleLevels = ScaleLevelsKeeper(transaction, arrivals)
    private val classReturn = ClassReturn(transaction)
    private val rubricReturn = RubricReturn(transaction, upserts)
    private val lostLevels = LostLevels(transaction)

    /** Call it in a savepoint. Left: nothing was written and the row waits. */
    suspend fun apply(row: DueRow, tombstone: RemoteContent.Tombstone): Either<ParkReason, Unit> = either {
        val key = tombstone.key
        val local = LocalVersion.read(transaction, key, row.known)
        val known = tombstone.asKnown(before = row.known)
        ensure(!hasToWait(local)) { ParkReason.IN_USE }
        val item = (local.row as? LocalRow.Present)?.item
        when {
            // The next push builds on the new `rev`. If its parent goes in this pull, it still goes with it
            key in madeAgain && local.isStored -> transaction.knownRows.put(known)
            local.isStored && neededRows.isNeeded(key, item) -> {
                if (key.collection == SyncCollectionType.Rubrics) rubricReturn.takeOverContent(row, tombstone).bind()
                bringBack(known, tombstone.by)
            }
            else -> {
                ensure(item == null || !neededRows.mayBeNeeded(item)) { ParkReason.IN_USE }
                end(key, local, tombstone.by)
                transaction.knownRows.put(known)
            }
        }
    }

    /** Before the last page every stored row; on it the grades of a scale that could not be deleted, and what [isPlaceOpen] says. */
    private suspend fun hasToWait(local: LocalVersion): Boolean =
        local.isStored && (!isLastPage || isBelowDeletedScale(local.row) || isPlaceOpen(local))

    /**
     * An unsent grade whose rubric or evaluation has a version on the server that this device could not take over. The criterion
     * may be gone in it, or the evaluation have another rubric, and the grade is then set aside with that version instead of
     * ending as a mere notice.
     */
    private suspend fun isPlaceOpen(local: LocalVersion): Boolean {
        val grade = (local.row as? LocalRow.Present)?.item as? SyncItem.CriterionGrade ?: return false
        if (!local.isUnsent || grade.owners.any { it in deletedInPage }) return false
        val rubricKey = transaction.localRows.rubricKeyOf(grade) ?: return false
        return transaction.parkedRows.all().map { RemoteRow.of(it) }.any { isNotTakenOver(it, setOf(rubricKey, grade.evaluationKey)) }
    }

    private suspend fun isNotTakenOver(parked: RemoteRow, keys: Set<RowKey>): Boolean {
        val key = parked.key?.takeIf { it in keys } ?: return false
        return parked.content !is RemoteContent.Tombstone && parked.rev != transaction.knownRows.find(key)?.rev
    }

    /** Scales go before their grades and take them along. So a scale whose grade is still here is itself still here. */
    private fun isBelowDeletedScale(local: LocalRow): Boolean =
        ((local as? LocalRow.Present)?.item as? SyncItem.Grade)?.parents.orEmpty().any { it in deletedInPage }

    private suspend fun bringBack(known: KnownRow, deviceId: String) {
        transaction.knownRows.put(known)
        transaction.recordChanged(listOf(known.key))
        // One that a restored account only lacks was not deleted by anybody
        if (known.key.collection == SyncCollectionType.Rubrics && !known.isFromBefore) {
            transaction.tellRubricIsBack(known.key, DeletedWhere.ELSEWHERE, deviceId)
        }
        if (known.key.collection != SyncCollectionType.Classes) return
        classReturn.sendMembersAgain(known.key)
        classReturn.completeMembers(known.key)
        classReturn.tell(known.key, wasDeletedHere = false) { deviceId }
    }

    private suspend fun end(key: RowKey, local: LocalVersion, deviceId: String) =
        when (RemoteRowRule.decide(isTombstone = true, isUnsent = local.isLostByDelete, isStored = local.isStored)) {
            RemoteRowAction.SETTLE -> transaction.changes.drop(key)
            else -> {
                delete(key, local, deviceId)
                tellLostLevel(local, deviceId)
                tellLostScale(key, local, deviceId)
            }
        }

    /** Only for another device's deletion: what the teacher deleted here is settled above. */
    private suspend fun tellLostLevel(local: LocalVersion, deviceId: String) {
        val grade = (local.row as? LocalRow.Present)?.item as? SyncItem.Grade ?: return
        lostLevels.tellDeleted(grade, deviceId)
    }

    /**
     * Only for a scale that was stored here. A device that downloads for the first time gets tombstones of scales it never had,
     * and may hold rubrics that name them.
     */
    private suspend fun tellLostScale(key: RowKey, local: LocalVersion, deviceId: String) {
        if (key.collection != SyncCollectionType.GradeScales || !local.isStored) return
        lostLevels.tellScaleDeleted(key.components.first(), deviceId)
    }

    /** The entries come after the delete, and which of them are real is asked before it, while the rows can be compared. */
    private suspend fun delete(key: RowKey, local: LocalVersion, deviceId: String) {
        if (key.collection == SyncCollectionType.GradeScales) scaleLevels.keepLevelsOf(key.components.first(), deviceId)
        val children = transaction.rowWriter.unsentBelow(key).map { child ->
            UnsentRow(child, LocalVersion.read(transaction, child, transaction.knownRows.find(child)), cause = key)
        }
        deletedElsewhere.settle(children + UnsentRow(key, local, cause = key)) { transaction.rowWriter.delete(key) }
    }
}
