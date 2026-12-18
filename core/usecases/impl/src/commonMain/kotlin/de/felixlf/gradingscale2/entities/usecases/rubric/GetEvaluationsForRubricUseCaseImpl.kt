package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal class GetEvaluationsForRubricUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
) : GetEvaluationsForRubricUseCase {
    override operator fun invoke(rubricId: String): Flow<ImmutableList<Evaluation>> =
        evaluationRepository.getEvaluationsByRubricId(rubricId)
}
