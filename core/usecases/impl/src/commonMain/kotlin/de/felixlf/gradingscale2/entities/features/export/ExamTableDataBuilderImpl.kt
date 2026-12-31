package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.settings.ResultRounding

/**
 * Default implementation of [ExamTableDataBuilder].
 */
internal class ExamTableDataBuilderImpl : ExamTableDataBuilder {

    override fun buildRows(
        gradeScale: GradeScale,
        options: TableExportOptions,
        totalPoints: Double,
        rounding: ResultRounding,
    ): List<ExamTableRow> {
        val sortedGrades = gradeScale.sortedGrades
        if (sortedGrades.isEmpty()) return emptyList()

        val effectiveTotal = if (totalPoints.isFinite() && totalPoints > 0.0) totalPoints else gradeScale.totalPoints
        fun pointsTextAt(percentage: Double) = rounding.neededPointsText(percentage * effectiveTotal, effectiveTotal, gradeScale)

        val rows = sortedGrades.mapIndexed { index, grade ->
            val minPercentage = grade.percentage
            val maxPercentage = if (index == 0) maxOf(1.0, grade.percentage) else sortedGrades[index - 1].percentage

            ExamTableRow(
                gradeName = grade.namedGrade,
                minPointsText = pointsTextAt(minPercentage),
                maxPointsText = pointsTextAt(maxPercentage),
                minPercentage = minPercentage,
                maxPercentage = maxPercentage,
            )
        }

        return if (options.sortDescending) {
            rows
        } else {
            rows.reversed()
        }
    }
}
