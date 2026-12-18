package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class CriterionGradeRepositoryImpl(
    private val criterionGradeDao: CriterionGradeDao,
) : CriterionGradeRepository {
    override fun getGradesForEvaluation(evaluationId: String): Flow<ImmutableList<CriterionGrade>> =
        criterionGradeDao.getGradesForEvaluation(evaluationId)
            .retryTransientErrors("grades for evaluation $evaluationId")
            .distinctUntilChanged()

    override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> =
        criterionGradeDao.getGradesForEvaluations(evaluationIds)
            .retryTransientErrors("grades for evaluations")
            .distinctUntilChanged()

    override fun getGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Flow<ImmutableList<CriterionGrade>> =
        criterionGradeDao.getGradesForStudent(evaluationId, studentId)
            .retryTransientErrors("grades for student $studentId")
            .distinctUntilChanged()

    override fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> =
        criterionGradeDao.getGradesForCriteria(criterionIds)
            .retryTransientErrors("grades for criteria")
            .distinctUntilChanged()

    override suspend fun upsertCriterionGrade(grade: CriterionGrade): Option<Unit> =
        criterionGradeDao.upsertCriterionGrade(grade)

    override suspend fun deleteCriterionGrade(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit> =
        criterionGradeDao.deleteCriterionGrade(evaluationId, studentId, criterionId)

    override suspend fun deleteGradesForCriteria(criterionIds: Collection<String>): Option<Unit> =
        criterionGradeDao.deleteGradesForCriteria(criterionIds)

    override suspend fun deleteGradesForStudent(
        evaluationId: String,
        studentId: String,
    ): Option<Unit> =
        criterionGradeDao.deleteGradesForStudent(evaluationId, studentId)

    override suspend fun deleteGradesForEvaluation(evaluationId: String): Option<Unit> =
        criterionGradeDao.deleteGradesForEvaluation(evaluationId)
}
