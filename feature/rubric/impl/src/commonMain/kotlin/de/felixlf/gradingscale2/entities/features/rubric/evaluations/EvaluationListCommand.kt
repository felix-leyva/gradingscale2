package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface EvaluationListCommand {
    /** Route argument as a command (editor pattern), so the Koin constructor stays default-free. */
    data class Load(val rubricId: String) : EvaluationListCommand

    data class Create(val name: String, val groupName: String) : EvaluationListCommand
}
