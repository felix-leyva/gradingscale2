package de.felixlf.gradingscale2.oldapp

sealed interface OldAppImportResult {
    data object NoOldData : OldAppImportResult

    data object AlreadyDone : OldAppImportResult

    /** [repairedValues] counts percentages and weights outside their range, which were moved to the nearest allowed one. */
    data class Imported(val scales: Int, val weightedGrades: Int, val repairedValues: Int) : OldAppImportResult

    data object Failed : OldAppImportResult
}
