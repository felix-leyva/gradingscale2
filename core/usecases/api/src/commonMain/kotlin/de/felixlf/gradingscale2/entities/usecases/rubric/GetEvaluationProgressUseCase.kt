package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Progress of many evaluations with one query for the grades. Exists beside GetEvaluationResultsUseCase because that
 * one observes a single evaluation in full, which is too expensive once per row. In evaluation storage order.
 */
fun interface GetEvaluationProgressUseCase {
    operator fun invoke(selection: EvaluationSelection): Flow<ImmutableList<EvaluationProgress>>
}
