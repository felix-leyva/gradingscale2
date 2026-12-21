package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.toPersistentList

/**
 * Pure criterion-grade transforms for the KStore backend, enforcing the same references the SQL backend
 * checks: an existing evaluation, a student on its roster (leavers included), and a *leaf* criterion of its rubric.
 */
internal object CriterionGradeStoreMutations {
    /** Inserts or replaces the grade keyed by (evaluation, student, criterion); `None` on a dangling reference. */
    fun upsertGrade(
        current: RubricStoreData,
        grade: CriterionGrade,
    ): Option<RubricStoreData> = option {
        ensure(hasValidTarget(current, grade))
        val existingIndex = current.criterionGrades.indexOfFirst { it.hasSameKeyAs(grade) }
        val updatedGrades = if (existingIndex >= 0) {
            current.criterionGrades.replacingAt(existingIndex, grade)
        } else {
            current.criterionGrades.adding(grade)
        }
        current.copy(criterionGrades = updatedGrades)
    }

    /** Returns [current] itself when nothing matches so the store can skip the write. */
    fun deleteMatching(
        current: RubricStoreData,
        predicate: (CriterionGrade) -> Boolean,
    ): RubricStoreData {
        if (current.criterionGrades.none(predicate)) return current
        return current.copy(criterionGrades = current.criterionGrades.filterNot(predicate).toPersistentList())
    }

    private fun hasValidTarget(
        current: RubricStoreData,
        grade: CriterionGrade,
    ): Boolean {
        val evaluation = current.evaluations.firstOrNull { it.id == grade.evaluationId } ?: return false
        val rubric = current.rubrics.firstOrNull { it.id == evaluation.rubricId } ?: return false
        return evaluation.roster.any { it.studentId == grade.studentId } && grade.criterionId in rubric.leafCriterionIds
    }

    private fun CriterionGrade.hasSameKeyAs(other: CriterionGrade): Boolean =
        evaluationId == other.evaluationId && studentId == other.studentId && criterionId == other.criterionId
}
