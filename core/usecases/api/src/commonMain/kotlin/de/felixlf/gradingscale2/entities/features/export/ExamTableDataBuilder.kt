package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.settings.ResultRounding

/**
 * Interface for building exam table row models from a grade scale.
 */
interface ExamTableDataBuilder {
    /**
     * Builds the exam table rows based on the grade scale and options.
     *
     * @param gradeScale The source grade scale.
     * @param options The export options controlling sorting and intervals.
     * @param totalPoints Total points for calculation.
     * @param rounding How the points are written. A range ends with the text the next better grade starts with.
     */
    fun buildRows(
        gradeScale: GradeScale,
        options: TableExportOptions,
        totalPoints: Double,
        rounding: ResultRounding,
    ): List<ExamTableRow>
}
