package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface EvaluationListCommand {
    /** Route argument as a command (editor pattern), so the Koin constructor stays default-free. */
    data class Load(val rubricId: String) : EvaluationListCommand

    /** [name] raw: the UIModel trims it, blank is allowed (spec §5.6). */
    data class Create(val name: String, val classId: String) : EvaluationListCommand
}
