package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option

fun interface DeleteEvaluationUseCase {
    suspend operator fun invoke(evaluationId: String): Option<Unit>
}
