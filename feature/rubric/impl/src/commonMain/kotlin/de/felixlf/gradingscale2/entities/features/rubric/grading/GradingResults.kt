package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults

/**
 * GetEvaluationResultsUseCase's null split from "not emitted yet": stateIn starts at Loading and a null emission is
 * Unavailable (rubric or scale deleted), so opening the screen never flashes "no longer available".
 */
internal sealed interface GradingResults {
    data object Loading : GradingResults

    data object Unavailable : GradingResults

    data class Loaded(val results: EvaluationResults) : GradingResults
}
