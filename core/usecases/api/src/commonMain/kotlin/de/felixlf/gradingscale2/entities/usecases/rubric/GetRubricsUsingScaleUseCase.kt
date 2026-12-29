package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.coroutines.flow.Flow

/** The rubrics whose results a deletion of the scale hides: every readable one on it that has grades. */
fun interface GetRubricsUsingScaleUseCase {
    operator fun invoke(gradeScaleId: String): Flow<RubricsUsingScale>
}
