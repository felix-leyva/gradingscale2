package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeCriterionGradeDao(
    private val state: FakeRubricStateHolder,
) : CriterionGradeDao {
    override fun getGradesForEvaluation(evaluationId: String): Flow<ImmutableList<CriterionGrade>> =
        state.snapshot
            .map { snap -> snap.grades.filter { it.evaluationId == evaluationId }.toImmutableList() }
            .distinctUntilChanged()

    override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
        val idSet = evaluationIds.toSet()
        if (idSet.isEmpty()) return flowOf(persistentListOf())
        return state.snapshot
            .map { snap -> snap.grades.filter { it.evaluationId in idSet }.toImmutableList() }
            .distinctUntilChanged()
    }

    override fun getGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Flow<ImmutableList<CriterionGrade>> =
        state.snapshot
            .map { snap ->
                snap.grades
                    .filter { it.evaluationId == evaluationId && it.studentId == studentId }
                    .toImmutableList()
            }
            .distinctUntilChanged()

    override fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
        val idSet = criterionIds.toSet()
        if (idSet.isEmpty()) return flowOf(persistentListOf())
        return state.snapshot
            .map { snap -> snap.grades.filter { it.criterionId in idSet }.toImmutableList() }
            .distinctUntilChanged()
    }

    override suspend fun upsertCriterionGrade(grade: CriterionGrade): Option<Unit> = option {
        ensure(!state.shouldFail)
        val snap = state.snapshot.value
        val evaluation = ensureNotNull(snap.evaluations.firstOrNull { it.id == grade.evaluationId })
        ensure(evaluation.students.any { it.student.id == grade.studentId })
        val rubric = ensureNotNull(snap.rubrics.firstOrNull { it.id == evaluation.rubricId })
        ensure(grade.criterionId in rubric.leafCriterionIds)

        state.snapshot.update { current ->
            val index = current.grades.indexOfFirst {
                it.evaluationId == grade.evaluationId &&
                    it.studentId == grade.studentId &&
                    it.criterionId == grade.criterionId
            }
            val updatedGrades = if (index >= 0) {
                current.grades.toMutableList().apply { set(index, grade) }.toImmutableList()
            } else {
                (current.grades + grade).toImmutableList()
            }
            current.copy(grades = updatedGrades)
        }
    }

    override suspend fun deleteCriterionGrade(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit> =
        deleteMatching {
            it.evaluationId == evaluationId &&
                it.studentId == studentId &&
                it.criterionId == criterionId
        }

    override suspend fun deleteGradesForCriteria(criterionIds: Collection<String>): Option<Unit> {
        val idSet = criterionIds.toSet()
        if (idSet.isEmpty()) return option { ensure(!state.shouldFail) }
        return deleteMatching { it.criterionId in idSet }
    }

    override suspend fun deleteGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Option<Unit> =
        deleteMatching { it.evaluationId == evaluationId && it.studentId == studentId }

    override suspend fun deleteGradesForEvaluation(evaluationId: String): Option<Unit> =
        deleteMatching { it.evaluationId == evaluationId }

    private suspend fun deleteMatching(predicate: (CriterionGrade) -> Boolean): Option<Unit> = option {
        ensure(!state.shouldFail)
        state.snapshot.update { current ->
            current.copy(grades = current.grades.filterNot(predicate).toImmutableList())
        }
    }
}
