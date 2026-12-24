package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/**
 * What the evaluation list must remember when Android ends the app. [knownIds] = the evaluations it had shown, so one that
 * was created elsewhere meanwhile is still found and never hidden by the filter. Null while nothing is known, and with
 * the filter All, which hides no new evaluation: all ids would only make the saved state large.
 */
internal data class SavedEvaluationFilter(
    val filter: EvaluationFilter = EvaluationFilter.All,
    val knownIds: Set<String>? = null,
)
