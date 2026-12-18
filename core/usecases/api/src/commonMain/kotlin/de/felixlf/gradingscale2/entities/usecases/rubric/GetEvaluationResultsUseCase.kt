package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.coroutines.flow.Flow

/**
 * Reactively computes student results for an evaluation from stored criterion grades so weight or
 * scale updates recalculate automatically without persisting derived totals.
 */
fun interface GetEvaluationResultsUseCase {
    operator fun invoke(evaluationId: String): Flow<EvaluationResults?>
}
