package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding

internal data class EvaluationExportUIState(
    /** Null until read. */
    val grades: EvaluationGrades? = null,
    val hasReadFailed: Boolean = false,
    val showsCriteria: Boolean = true,
    /** A dialog of the system is open, or a file is being written. */
    val isBusy: Boolean = false,
    val error: TableExportError? = null,
    val rounding: ResultRounding = CalculationStrategies.defaultRounding,
) {
    val canDeliver: Boolean = grades != null && !isBusy

    /** Without pupil data: a printed state must not quote it. */
    override fun toString(): String = "EvaluationExportUIState(isLoaded=${grades != null}, isBusy=$isBusy)"
}
