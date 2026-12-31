package de.felixlf.gradingscale2.features.list.exportdialog

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import de.felixlf.gradingscale2.entities.features.export.ExportExamTableUIState
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import kotlinx.collections.immutable.toImmutableList

/**
 * PreviewParameterProvider generating diverse [ExportExamTableUIState] instances
 * for previewing the export dialog and its subcomponents.
 */
internal class ExportExamTablePreviewParameterProvider : PreviewParameterProvider<ExportExamTableUIState> {

    companion object {
        private val sampleScale: GradeScale by lazy { MockGradeScalesGenerator().gradeScales.first() }

        private fun createPreviewState(
            gradeScale: GradeScale?,
            totalPoints: Double,
            options: TableExportOptions,
            headers: TableHeaders,
        ): ExportExamTableUIState {
            val grades = gradeScale?.sortedGrades.orEmpty()
            fun pointsTextAt(percentage: Double) =
                CalculationStrategies.defaultRounding.neededPointsText(percentage * totalPoints, totalPoints, gradeScale)
            val rows = grades.mapIndexed { index, grade ->
                val maxPercentage = if (index == 0) 1.0 else grades[index - 1].percentage
                ExamTableRow(
                    gradeName = grade.namedGrade,
                    minPointsText = pointsTextAt(grade.percentage),
                    maxPointsText = pointsTextAt(maxPercentage),
                    minPercentage = grade.percentage,
                    maxPercentage = maxPercentage,
                )
            }
            return ExportExamTableUIState(
                gradeScale = gradeScale,
                totalPoints = totalPoints,
                options = options,
                headers = headers,
                rows = (if (options.sortDescending) rows else rows.reversed()).toImmutableList(),
            )
        }
    }

    override val values: Sequence<ExportExamTableUIState> = sequenceOf(
        createPreviewState(
            gradeScale = sampleScale,
            totalPoints = 25.0,
            options = TableExportOptions(includePercentage = true, showAsRange = false, sortDescending = true),
            headers = TableHeaders("Grade", "Points Needed", "Min %"),
        ),
        createPreviewState(
            gradeScale = sampleScale,
            totalPoints = 50.0,
            options = TableExportOptions(includePercentage = true, showAsRange = true, sortDescending = true),
            headers = TableHeaders("Grade", "Points", "% Range"),
        ),
        createPreviewState(
            gradeScale = sampleScale,
            totalPoints = 100.0,
            options = TableExportOptions(includePercentage = true, showAsRange = false, sortDescending = false),
            headers = TableHeaders("Grade", "Min Points", "Min %"),
        ),
        createPreviewState(
            gradeScale = sampleScale,
            totalPoints = 20.0,
            options = TableExportOptions(includePercentage = false, showAsRange = false, sortDescending = true),
            headers = TableHeaders("Grade", "Points", "Percentage"),
        ),
        createPreviewState(
            gradeScale = sampleScale,
            totalPoints = 40.0,
            options = TableExportOptions(),
            headers = TableHeaders("Grade", "Points", "%"),
        ).copy(saveFailure = ExportSaveResult.Stopped(ExportSaveStop.NoSpace)),
        createPreviewState(
            gradeScale = null,
            totalPoints = 10.0,
            options = TableExportOptions(),
            headers = TableHeaders(),
        ),
    )
}
