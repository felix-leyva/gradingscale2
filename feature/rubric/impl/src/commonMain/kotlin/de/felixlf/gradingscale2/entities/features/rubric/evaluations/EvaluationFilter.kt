package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/** Which evaluations the list shows. */
internal sealed interface EvaluationFilter {
    /** Of all active classes: last year's classes would fill the list. */
    data object All : EvaluationFilter

    data class OfClass(val classId: String) : EvaluationFilter

    /** Of all archived classes, so that their grades stay easy to find. */
    data object Archived : EvaluationFilter
}
