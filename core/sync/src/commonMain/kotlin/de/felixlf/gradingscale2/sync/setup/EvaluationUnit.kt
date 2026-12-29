package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** An evaluation with its roster and grades. */
internal class EvaluationUnit(
    val evaluation: SyncItem.Evaluation,
    val roster: ImmutableList<SyncItem.RosterRow>,
    val grades: ImmutableList<SyncItem.CriterionGrade>,
) {
    val items: ImmutableList<SyncItem> = (listOf<SyncItem>(evaluation) + roster + grades).toImmutableList()

    fun withId(id: String): EvaluationUnit = EvaluationUnit(
        evaluation = evaluation.copy(id = id),
        roster = roster.map { it.copy(evaluationId = id) }.toImmutableList(),
        grades = grades.map { it.copy(evaluationId = id) }.toImmutableList(),
    )
}
