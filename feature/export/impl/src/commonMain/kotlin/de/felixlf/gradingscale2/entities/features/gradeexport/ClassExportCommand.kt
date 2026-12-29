package de.felixlf.gradingscale2.entities.features.gradeexport

internal sealed interface ClassExportCommand {
    data class Load(val classId: String) : ClassExportCommand

    data class Toggle(val evaluationId: String) : ClassExportCommand

    data object SelectAll : ClassExportCommand

    data object DeselectAll : ClassExportCommand

    /** Also "Try again" after a failed read. */
    data object Continue : ClassExportCommand

    data object Back : ClassExportCommand

    data class Save(val texts: TableTexts, val decimalSeparator: Char) : ClassExportCommand

    data class Copy(val texts: TableTexts, val decimalSeparator: Char) : ClassExportCommand
}
