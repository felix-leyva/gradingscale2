package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * Persists a rubric (generating an ID when blank) and normalizes descriptor `rubricId` references
 * so draft and published saves share one atomic write path.
 */
fun interface UpsertRubricUseCase {
    suspend operator fun invoke(
        rubric: Rubric,
        isDraft: Boolean,
    ): Option<String>

    suspend operator fun invoke(rubric: Rubric): Option<String> = invoke(rubric, rubric.isDraft)
}
