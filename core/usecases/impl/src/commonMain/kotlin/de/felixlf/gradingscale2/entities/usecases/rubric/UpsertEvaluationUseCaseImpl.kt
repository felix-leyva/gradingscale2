package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository

internal class UpsertEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val idGenerator: RubricIdGenerator,
) : UpsertEvaluationUseCase {
    override suspend operator fun invoke(evaluation: Evaluation): Option<String> {
        val targetId = evaluation.id.ifBlank { idGenerator() }
        return evaluationRepository.upsertEvaluation(evaluation.copy(id = targetId))
    }
}
