package de.felixlf.gradingscale2.daosimpl

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.store.RubricStore
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal class CriterionGradeDaoStoreImpl(
    private val rubricStore: RubricStore,
) : CriterionGradeDao {
    // Same primary-key order as the SQL backend's grade queries, independent of insertion order.
    private val gradeOrder = compareBy(CriterionGrade::evaluationId, CriterionGrade::studentId, CriterionGrade::criterionId)

    override fun getGradesForEvaluation(evaluationId: String): Flow<ImmutableList<CriterionGrade>> =
        observeGrades { it.evaluationId == evaluationId }

    override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
        val idSet = evaluationIds.toSet()
        if (idSet.isEmpty()) return flowOf(persistentListOf())
        return observeGrades { it.evaluationId in idSet }
    }

    override fun getGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Flow<ImmutableList<CriterionGrade>> =
        observeGrades { it.evaluationId == evaluationId && it.studentId == studentId }

    override fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
        val idSet = criterionIds.toSet()
        if (idSet.isEmpty()) return flowOf(persistentListOf())
        return observeGrades { it.criterionId in idSet }
    }

    override suspend fun upsertCriterionGrade(grade: CriterionGrade): Option<Unit> =
        rubricStore.update { current -> CriterionGradeStoreMutations.upsertGrade(current, grade) }

    override suspend fun deleteCriterionGrade(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit> =
        deleteMatchingGrades {
            it.evaluationId == evaluationId &&
                it.studentId == studentId &&
                it.criterionId == criterionId
        }

    override suspend fun deleteGradesForCriteria(criterionIds: Collection<String>): Option<Unit> {
        val idSet = criterionIds.toSet()
        if (idSet.isEmpty()) return Some(Unit)
        return deleteMatchingGrades { it.criterionId in idSet }
    }

    override suspend fun deleteGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Option<Unit> =
        deleteMatchingGrades { it.evaluationId == evaluationId && it.studentId == studentId }

    override suspend fun deleteGradesForEvaluation(evaluationId: String): Option<Unit> =
        deleteMatchingGrades { it.evaluationId == evaluationId }

    private fun observeGrades(predicate: (CriterionGrade) -> Boolean): Flow<ImmutableList<CriterionGrade>> =
        rubricStore.data
            .map { data -> data.criterionGrades.filter(predicate).sortedWith(gradeOrder).toImmutableList() }
            .distinctUntilChanged()

    private suspend fun deleteMatchingGrades(predicate: (CriterionGrade) -> Boolean): Option<Unit> =
        rubricStore.update { current -> Some(CriterionGradeStoreMutations.deleteMatching(current, predicate)) }
}
