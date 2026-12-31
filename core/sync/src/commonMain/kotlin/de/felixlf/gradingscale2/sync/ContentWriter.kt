package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The one place where a pull writes an upserted row, for line 1 and for a merged rubric of line 3. A rubric takes along the
 * grades on criteria it no longer has, and an evaluation that gets another rubric those on the old one. So it waits for the
 * last page if there are any: only then this device knows which of them the other one deleted itself, and that no later page
 * brings the criterion back.
 */
internal class ContentWriter(
    private val transaction: SyncTransaction,
    private val lostGrades: LostGrades,
    private val shelf: GradeShelf,
    private val arrivals: RubricArrivalWatch,
    private val isLastPage: Boolean,
) {
    private val lostLevels = LostLevels(transaction)

    /** Left: nothing was written and the row waits. [deviceId] wrote the server's version, for notices and arrivals. */
    suspend fun write(item: SyncItem, deviceId: String): Either<ParkReason, Unit> = either {
        val levelKeys = (item as? SyncItem.Rubric)?.let { lostLevels.keysOf(it.key) }
        val lost = gradesLostBy(item)
        ensure(isLastPage || lost.isEmpty()) { ParkReason.IN_USE }
        if (item is SyncItem.Evaluation) rememberOldRubricOf(item)
        lost.forEach { (rubricKey, grades) -> lostGrades.settle(rubricKey, grades, deviceId) }
        if (item is SyncItem.Rubric) arrivals.beforeWrite(item.key, deviceId)
        ensure(transaction.rowWriter.write(item)) { reasonWithoutPlace() }
        if (item is SyncItem.Rubric) lostLevels.tellRemoved(levelKeys, item, deviceId)
    }

    /** By the rubric that has their criteria: of an evaluation more than one can, if an earlier version of sync left grades behind. */
    private suspend fun gradesLostBy(item: SyncItem): Map<RowKey, ImmutableList<SyncItem.CriterionGrade>> {
        val lost = when (item) {
            is SyncItem.Rubric -> transaction.rowWriter.gradesLostBy(item)
            is SyncItem.Evaluation -> transaction.rowWriter.gradesLostBy(item)
            else -> persistentListOf()
        }
        val rubricKeys = lost.map { it.criterionId }.distinct().associateWith { transaction.relations.rubricWith(it) }
        return lost.groupBy { checkNotNull(rubricKeys[it.criterionId]) }.mapValues { (_, grades) -> grades.toImmutableList() }
    }

    /** Also without a grade on it here: one that is new to this device can come later in the page, after the old rubric went. */
    private suspend fun rememberOldRubricOf(evaluation: SyncItem.Evaluation) {
        val stored = (transaction.localRows.read(evaluation.key) as? LocalRow.Present)?.item as? SyncItem.Evaluation ?: return
        if (stored.rubricId == evaluation.rubricId) return
        shelf.rememberNames(stored.parents.first { it.collection == SyncCollectionType.Rubrics })
    }

    /** What [LocalRowWriter.write] finds no place for misses its criterion, which may come with a rubric that waits. */
    private fun reasonWithoutPlace(): ParkReason = if (isLastPage) ParkReason.MISSING_PARENT else ParkReason.IN_USE
}
