package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/** The same texts as in the table for Word, for the preview and the file. */
internal object ExamTableTexts {
    fun points(row: ExamTableRow, showAsRange: Boolean): String =
        if (showAsRange) range(row.minPoints, row.maxPoints, unit = "") else minimumPoints(row).text

    fun percentage(row: ExamTableRow, showAsRange: Boolean): String = if (showAsRange) {
        range(row.minPercentage * 100, row.maxPercentage * 100, unit = "%")
    } else {
        minimumPercentage(row).text
    }

    /** A threshold is a cell of its own kind, so that the preview and the number in the file cannot differ. */
    fun minimumPoints(row: ExamTableRow) = TableCell.Number(row.minPoints.stringWithDecimals(), isMinimum = true)

    fun minimumPercentage(row: ExamTableRow) =
        TableCell.Number((row.minPercentage * 100).stringWithDecimals(), isMinimum = true, isPercent = true)

    private fun range(from: Double, to: Double, unit: String): String =
        "${from.stringWithDecimals()}$unit – ${to.stringWithDecimals()}$unit"
}
