package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The grade table as the preview shows it, for the file. */
internal object ExamTableSheet {
    fun of(rows: List<ExamTableRow>, options: TableExportOptions, headers: TableHeaders, decimalSeparator: Char) = SheetTable(
        header = line(
            options,
            TableCell.Text(headers.gradeTitle),
            TableCell.Text(headers.pointsTitle),
            TableCell.Text(headers.percentageTitle),
        ),
        rows = rows.map { row ->
            line(
                options,
                TableCell.Grade(row.gradeName),
                if (options.showAsRange) {
                    range(ExamTableTexts.points(row, showAsRange = true), decimalSeparator)
                } else {
                    ExamTableTexts.minimumPoints(row)
                },
                if (options.showAsRange) {
                    range(ExamTableTexts.percentage(row, showAsRange = true), decimalSeparator)
                } else {
                    ExamTableTexts.minimumPercentage(row)
                },
            )
        }.toImmutableList(),
    )

    /** Two numbers are no number, so a range is a text, and the only one in which the app writes the device's separator. */
    private fun range(shown: String, decimalSeparator: Char): TableCell =
        TableCell.Text(if (decimalSeparator == ',') shown.replace('.', ',') else shown)

    private fun line(options: TableExportOptions, grade: TableCell, points: TableCell, percentage: TableCell): ImmutableList<TableCell> =
        listOfNotNull(grade, points, percentage.takeIf { options.includePercentage }).toImmutableList()
}
