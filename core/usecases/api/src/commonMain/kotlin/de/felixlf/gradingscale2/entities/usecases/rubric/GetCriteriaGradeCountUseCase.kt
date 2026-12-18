package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Observes aggregated grade counts across an explicit list of leaf [criterionIds].
 */
fun interface GetCriteriaGradeCountUseCase {
    operator fun invoke(criterionIds: ImmutableList<String>): Flow<CriterionGradeCount>
}
