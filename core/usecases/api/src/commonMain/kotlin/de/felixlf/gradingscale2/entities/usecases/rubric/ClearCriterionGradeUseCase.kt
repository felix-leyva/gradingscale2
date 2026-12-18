package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option

fun interface ClearCriterionGradeUseCase {
    suspend operator fun invoke(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit>
}
