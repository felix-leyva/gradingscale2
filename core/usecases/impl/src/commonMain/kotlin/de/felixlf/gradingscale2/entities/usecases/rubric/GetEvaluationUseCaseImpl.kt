package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import kotlinx.coroutines.flow.Flow

internal class GetEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
) : GetEvaluationUseCase {
    override operator fun invoke(evaluationId: String): Flow<Evaluation?> =
        evaluationRepository.getEvaluationById(evaluationId)
}
