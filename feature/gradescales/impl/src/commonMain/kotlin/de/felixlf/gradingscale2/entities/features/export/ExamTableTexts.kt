package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/** The same texts as in the table for Word, for the preview and the file. */
internal object ExamTableTexts {
    fun points(row: ExamTableRow, showAsRange: Boolean): String = text(row.minPoints, row.maxPoints, unit = "", showAsRange)

    fun percentage(row: ExamTableRow, showAsRange: Boolean): String =
        text(row.minPercentage * 100, row.maxPercentage * 100, unit = "%", showAsRange)

    private fun text(from: Double, to: Double, unit: String, showAsRange: Boolean): String {
        val start = from.stringWithDecimals() + unit
        return if (showAsRange) "$start – ${to.stringWithDecimals()}$unit" else "≥ $start"
    }
}
