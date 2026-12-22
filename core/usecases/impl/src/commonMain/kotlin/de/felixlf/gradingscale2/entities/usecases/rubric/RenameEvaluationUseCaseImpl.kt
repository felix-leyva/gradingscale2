package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository

/** One update-only write without reading first: a read followed by an upsert could create a deleted evaluation again. */
internal class RenameEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
) : RenameEvaluationUseCase {
    override suspend fun invoke(evaluationId: String, name: String): Option<Unit> =
        evaluationRepository.renameEvaluation(evaluationId, name.trim())
}
