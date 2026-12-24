package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface EvaluationListCommand {
    data class ChooseFilter(val filter: EvaluationFilter) : EvaluationListCommand
}
