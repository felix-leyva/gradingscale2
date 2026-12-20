package de.felixlf.gradingscale2.entities.features.rubric.grading

internal sealed interface GradeStudentCommand {
    /** Route arguments as a command (editor pattern); a repeated Load with the same ids is a no-op. */
    data class Load(val evaluationId: String, val studentId: String) : GradeStudentCommand
}
