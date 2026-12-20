package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import de.felixlf.gradingscale2.entities.rubric.EvaluationEditor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal class EditEvaluationUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val idGenerator: RubricIdGenerator,
) : EditEvaluationUseCase {
    override suspend fun invoke(evaluationId: String, edit: EvaluationEdit): Option<Unit> = option {
        // The repository retries transient read errors forever; the cap turns a read that never answers into None.
        val stored = withTimeoutOrNull(EditEvaluationUseCase.READ_TIMEOUT_MILLIS) {
            evaluationRepository.getEvaluationById(evaluationId).first()
        }
        ensureNotNull(stored)
        val edited = EvaluationEditor.apply(stored, edit, idGenerator::invoke)
        // An unchanged evaluation skips the upsert, which would otherwise re-sync students and grades for nothing.
        if (edited != stored) evaluationRepository.upsertEvaluation(edited).bind()
    }
}
