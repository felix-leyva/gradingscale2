package de.felixlf.gradingscale2.entities.features.gradeexport

internal sealed interface TableExportOutcome {
    data object Delivered : TableExportOutcome

    /** By the teacher, so there is nothing to tell. */
    data object Cancelled : TableExportOutcome

    data class Failed(val error: TableExportError) : TableExportOutcome
}
