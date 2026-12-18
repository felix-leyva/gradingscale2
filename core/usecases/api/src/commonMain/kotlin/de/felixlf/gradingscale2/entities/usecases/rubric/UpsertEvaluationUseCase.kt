package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

fun interface UpsertEvaluationUseCase {
    suspend operator fun invoke(evaluation: Evaluation): Option<String>
}
