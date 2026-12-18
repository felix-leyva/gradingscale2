package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.coroutines.flow.Flow

fun interface GetEvaluationUseCase {
    operator fun invoke(evaluationId: String): Flow<Evaluation?>
}
