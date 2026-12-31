package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Rules 7 to 9 for the evaluations with their rosters and grades, after the rubrics, so that they are compared with the
 * ids they will have. Stale grades go here, on every evaluation.
 */
internal class EvaluationSettling(
    private val local: LocalContent,
    private val account: AccountContent,
    private val rubricMoves: Map<String, RubricMove>,
    private val newId: () -> String,
) {
    private val rosters = local.rows.filterIsInstance<SyncItem.RosterRow>().groupBy { it.evaluationId }
    private val grades = local.rows.filterIsInstance<SyncItem.CriterionGrade>().groupBy { it.evaluationId }

    fun settle(): ImmutableList<UnitChange> =
        local.rows.filterIsInstance<SyncItem.Evaluation>().map { settle(it) }.toImmutableList()

    private fun settle(stored: SyncItem.Evaluation): UnitChange {
        val roster = rosters[stored.id].orEmpty()
        val storedGrades = grades[stored.id].orEmpty()
        val move = rubricMoves[stored.rubricId]
        val kept = withoutStale(stored.rubricId, storedGrades).map { move?.apply(it) ?: it }
        val moved = stored.copy(rubricId = move?.toId ?: stored.rubricId)
        val mine = EvaluationUnit(moved, roster.toImmutableList(), kept.toImmutableList())
        val after = if (conflicts(mine, stored.rubricId)) mine.withId(newId()) else mine
        return UnitChange(
            removed = (listOf(stored.key) + roster.map { it.key } + storedGrades.map { it.key }).toImmutableList(),
            put = after.items,
        )
    }

    /**
     * A grade whose criterion is no leaf of its rubric: only a database where an earlier version of sync gave an evaluation
     * another rubric has them. No screen shows them, no result counts them and no server takes them. The only data a
     * combination drops.
     */
    private fun withoutStale(rubricId: String, stored: List<SyncItem.CriterionGrade>): List<SyncItem.CriterionGrade> {
        val leaves = local.rubricsById.getValue(rubricId).leafCriterionIds
        return stored.filter { it.criterionId in leaves }
    }

    /**
     * Whether the account has something else in the place of this evaluation or of one of its grades. Cells that only one
     * side has graded are no conflict: the engine combines them. Rows of a newer schema are compared too, or those here would
     * be written over them one day. An evaluation there that cannot be decoded is taken to be on the rubric that this one
     * had, so it is a conflict if this one has moved to another.
     *
     * So is one that the account deleted: it would come back under its id on another rubric. A device that still has it and
     * has renamed it would then send the old rubric again, and the grades here would be lost.
     */
    private fun conflicts(mine: EvaluationUnit, storedRubricId: String): Boolean {
        val key = mine.evaluation.key
        val theirs = account.appliedItem(key) as SyncItem.Evaluation?
        if (account.isDeleted(key)) return mine.evaluation.rubricId != storedRubricId
        if (theirs == null && !account.isUnreadable(key)) return false
        val rubricIdThere = theirs?.rubricId ?: storedRubricId
        val isElsewhere = rubricIdThere != mine.evaluation.rubricId || (theirs != null && theirs.classId != mine.evaluation.classId)
        return isElsewhere || mine.grades.any { differs(it) }
    }

    private fun differs(grade: SyncItem.CriterionGrade): Boolean =
        account.appliedItem(grade.key)?.let { ContentHash.of(it) != ContentHash.of(grade) } == true
}
