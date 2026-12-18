package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository

internal class DeleteEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
) : DeleteEvaluationUseCase {
    override suspend operator fun invoke(evaluationId: String): Option<Unit> =
        evaluationRepository.deleteEvaluation(evaluationId)
}
