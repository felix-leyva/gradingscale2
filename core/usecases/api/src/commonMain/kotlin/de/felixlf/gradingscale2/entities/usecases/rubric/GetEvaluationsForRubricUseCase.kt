package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

fun interface GetEvaluationsForRubricUseCase {
    operator fun invoke(rubricId: String): Flow<ImmutableList<Evaluation>>
}
