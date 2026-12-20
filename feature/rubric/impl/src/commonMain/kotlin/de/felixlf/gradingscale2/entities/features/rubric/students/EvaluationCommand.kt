package de.felixlf.gradingscale2.entities.features.rubric.students

internal sealed interface EvaluationCommand {
    /** Route argument as a command (editor pattern), so the Koin constructor stays default-free. */
    data class Load(val evaluationId: String) : EvaluationCommand

    data class UpdateDetails(val name: String, val groupName: String) : EvaluationCommand

    /** Raw text from the add field or the paste form; parsed here so both paths share StudentNameParser. */
    data class AddStudents(val text: String) : EvaluationCommand

    data class RenameStudent(val studentId: String, val name: String) : EvaluationCommand

    /**
     * [confirmed] false = the row looked ungraded: the UIModel re-checks fresh results first and asks for confirmation
     * (UIEvent.ConfirmRemoval) if grades exist now. true = sent from the confirmation overlay; removed without Undo.
     */
    data class RemoveStudent(val studentId: String, val confirmed: Boolean) : EvaluationCommand

    data object Delete : EvaluationCommand
}
