package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult

/** Why a table did not get out of the app. */
internal sealed interface TableExportError {
    data class NotSaved(val failure: ExportSaveResult.Stopped) : TableExportError

    data object NotCopied : TableExportError
}
