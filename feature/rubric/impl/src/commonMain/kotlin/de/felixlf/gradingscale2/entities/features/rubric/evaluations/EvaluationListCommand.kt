package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface EvaluationListCommand {
    /** Route argument as a command (editor pattern), so the Koin constructor stays default-free. */
    data class Load(val rubricId: String) : EvaluationListCommand

    data class ChooseFilter(val filter: EvaluationFilter) : EvaluationListCommand

    /** An evaluation was created for this class: a filter that would hide it changes to the class. */
    data class ShowNewEvaluation(val classId: String) : EvaluationListCommand
}
