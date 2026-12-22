package de.felixlf.gradingscale2.entities.features.rubric.students

/** Name and deletion only: the students belong to the class (§5.5) and are edited there. */
internal sealed interface EvaluationCommand {
    /** Route argument as a command (editor pattern), so the Koin constructor stays default-free. */
    data class Load(val evaluationId: String) : EvaluationCommand

    data class Rename(val name: String) : EvaluationCommand

    data object Delete : EvaluationCommand
}
