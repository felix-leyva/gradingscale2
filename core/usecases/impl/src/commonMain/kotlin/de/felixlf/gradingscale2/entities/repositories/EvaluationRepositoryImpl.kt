package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class EvaluationRepositoryImpl(
    private val evaluationDao: EvaluationDao,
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

    override suspend fun renameEvaluation(evaluationId: String, name: String): Option<Unit> =
        evaluationDao.renameEvaluation(evaluationId, name)

    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> =
        evaluationDao.deleteEvaluation(evaluationId)
}
