package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/** The same texts as in the table for Word, for the preview and the file. */
internal object ExamTableTexts {
    fun points(row: ExamTableRow, showAsRange: Boolean): String =
        if (showAsRange) "${row.minPointsText} – ${row.maxPointsText}" else minimumPoints(row).text

    fun percentage(row: ExamTableRow, showAsRange: Boolean): String = if (showAsRange) {
        "${percentText(row.minPercentage)}% – ${percentText(row.maxPercentage)}%"
    } else {
        minimumPercentage(row).text
    }

    /** A threshold is a cell of its own kind, so that the preview and the number in the file cannot differ. */
    fun minimumPoints(row: ExamTableRow) = TableCell.Number(row.minPointsText, isMinimum = true)

    fun minimumPercentage(row: ExamTableRow) =
        TableCell.Number(percentText(row.minPercentage), isMinimum = true, isPercent = true)

    /** A threshold of the scale, so it does not follow the setting for the numbers beside a grade. */
    private fun percentText(threshold: Double): String = (threshold * 100).stringWithDecimals()
}
