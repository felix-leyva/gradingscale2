package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option

/**
 * None = nothing was deleted: the write failed, or a rubric could not keep the levels of the scale, without which its results
 * could never come back.
 */
fun interface DeleteGradeScaleUseCase {
    suspend operator fun invoke(gradeScaleId: String): Option<Unit>
}
