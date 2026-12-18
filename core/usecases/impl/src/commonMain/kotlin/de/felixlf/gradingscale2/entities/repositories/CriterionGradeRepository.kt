package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal interface CriterionGradeRepository {
    fun getGradesForEvaluation(evaluationId: String): Flow<ImmutableList<CriterionGrade>>

    fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>>

    fun getGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Flow<ImmutableList<CriterionGrade>>

    fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>>

    suspend fun upsertCriterionGrade(grade: CriterionGrade): Option<Unit>

    suspend fun deleteCriterionGrade(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit>

    suspend fun deleteGradesForCriteria(criterionIds: Collection<String>): Option<Unit>

    suspend fun deleteGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Option<Unit>

    suspend fun deleteGradesForEvaluation(evaluationId: String): Option<Unit>
}
