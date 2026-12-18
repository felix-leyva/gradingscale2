package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.coroutines.flow.Flow

/**
 * Observes grade counts affected by deleting [criterionId] inside [rubricId], aggregating all child
 * sub-criteria when [criterionId] is a main criterion so confirmation prompts warn accurately.
 */
fun interface GetCriterionGradeCountUseCase {
    operator fun invoke(
        rubricId: String,
        criterionId: String,
    ): Flow<CriterionGradeCount>
}
