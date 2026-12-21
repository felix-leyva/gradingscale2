package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.TransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class EvaluationRepositoryImpl(
    private val evaluationDao: EvaluationDao,
    private val transitionalDao: TransitionalEvaluationClassDao,
) : EvaluationRepository {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        evaluationDao.getAllEvaluations()
            .retryTransientErrors("all evaluations")
            .distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        evaluationDao.getEvaluationsByRubricId(rubricId)
            .retryTransientErrors("evaluations for rubric $rubricId")
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        evaluationDao.getEvaluationById(id)
            .retryTransientErrors("evaluation $id")
            .distinctUntilChanged()

    override suspend fun upsertEvaluation(evaluation: Evaluation): Option<String> = option {
        evaluationDao.upsertEvaluation(evaluation).bind()
        evaluation.id
    }

    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> =
        evaluationDao.deleteEvaluation(evaluationId)

    override suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit> =
        transitionalDao.removeRosterStudent(evaluationId, studentId)

    override suspend fun updateDetails(evaluationId: String, name: String, className: String): Option<Unit> =
        transitionalDao.updateDetails(evaluationId, name, className)

    override suspend fun insertWithNewClass(evaluation: Evaluation, newClass: SchoolClass): Option<String> = option {
        transitionalDao.insertWithNewClass(evaluation, newClass).bind()
        evaluation.id
    }
}
