package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** The upsert's update path writes name and rubric only, so roster and grades cannot change here. */
internal class RenameEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
) : RenameEvaluationUseCase {
    override suspend fun invoke(evaluationId: String, name: String): Option<Unit> = option {
        // The repository retries transient read errors forever; the cap turns a read that never answers into None.
        val stored = ensureNotNull(
            withTimeoutOrNull(RenameEvaluationUseCase.READ_TIMEOUT_MILLIS) {
                evaluationRepository.getEvaluationById(evaluationId).first()
            },
        )
        val trimmedName = name.trim()
        if (trimmedName != stored.name) evaluationRepository.upsertEvaluation(stored.copy(name = trimmedName)).bind()
    }
}
