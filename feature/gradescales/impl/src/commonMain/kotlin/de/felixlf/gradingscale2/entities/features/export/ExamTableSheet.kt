package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The grade table as the preview shows it. */
internal object ExamTableSheet {
    fun of(rows: List<ExamTableRow>, options: TableExportOptions, headers: TableHeaders) = SheetTable(
        header = line(
            options,
            TableCell.Text(headers.gradeTitle),
            TableCell.Text(headers.pointsTitle),
            TableCell.Text(headers.percentageTitle),
        ),
        rows = rows.map { row ->
            line(
                options,
                TableCell.Text(row.gradeName),
                TableCell.Formatted(ExamTableTexts.points(row, options.showAsRange)),
                TableCell.Formatted(ExamTableTexts.percentage(row, options.showAsRange)),
            )
        }.toImmutableList(),
    )

    private fun line(options: TableExportOptions, grade: TableCell, points: TableCell, percentage: TableCell): ImmutableList<TableCell> =
        listOfNotNull(grade, points, percentage.takeIf { options.includePercentage }).toImmutableList()
}
