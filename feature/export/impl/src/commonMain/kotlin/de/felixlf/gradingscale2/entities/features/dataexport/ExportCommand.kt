package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.GradesCsvTexts

internal sealed interface ExportCommand {
    data class Toggle(
        val kind: ExportKind,
    ) : ExportCommand

    /** Saves what is chosen and not saved yet, so "Try again" makes no second copy. The words of the CSV come from the screen. */
    data class Export(
        val texts: GradesCsvTexts,
        val decimalSeparator: Char,
    ) : ExportCommand

    data object ShowInFolder : ExportCommand
}
