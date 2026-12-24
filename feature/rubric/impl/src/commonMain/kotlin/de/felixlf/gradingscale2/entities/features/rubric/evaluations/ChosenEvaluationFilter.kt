package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/**
 * The filter of the list. [awaitsEvaluation] = its class was chosen for a new evaluation that the list may not have yet,
 * so "no evaluations" does not mean that the class is gone.
 */
internal data class ChosenEvaluationFilter(
    val filter: EvaluationFilter,
    val awaitsEvaluation: Boolean = false,
)
