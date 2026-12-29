package de.felixlf.gradingscale2.entities.features.gradeexport

internal sealed interface EvaluationExportCommand {
    /** Also "Try again" after a failed read. */
    data class Load(val evaluationId: String) : EvaluationExportCommand

    data object ToggleCriteria : EvaluationExportCommand

    data class Save(val texts: TableTexts, val decimalSeparator: Char) : EvaluationExportCommand

    data class Copy(val texts: TableTexts, val decimalSeparator: Char) : EvaluationExportCommand
}
