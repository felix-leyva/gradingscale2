package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders

/**
 * Default implementation of [GradeScaleTableTsvFormatter].
 */
internal class GradeScaleTableTsvFormatterImpl : GradeScaleTableTsvFormatter {

    override fun format(rows: List<ExamTableRow>, options: TableExportOptions, headers: TableHeaders, decimalSeparator: Char): String {
        if (rows.isEmpty()) return ""

        val sb = StringBuilder()

        // Header
        val headerColumns = mutableListOf(headers.gradeTitle.sanitizeTsv(), headers.pointsTitle.sanitizeTsv())
        if (options.includePercentage) {
            headerColumns.add(headers.percentageTitle.sanitizeTsv())
        }
        sb.append(headerColumns.joinToString("\t")).append("\n")

        // Rows
        rows.forEach { row ->
            val pointsText = if (options.showAsRange) {
                "${row.minPointsText.withSeparator(decimalSeparator)} – ${row.maxPointsText.withSeparator(decimalSeparator)}"
            } else {
                "≥ ${row.minPointsText.withSeparator(decimalSeparator)}"
            }

            val rowColumns = mutableListOf(row.gradeName.sanitizeTsv(), pointsText)
            if (options.includePercentage) {
                val percentageText = if (options.showAsRange) {
                    "${(row.minPercentage * 100).tableText(decimalSeparator)}% – ${(row.maxPercentage * 100).tableText(decimalSeparator)}%"
                } else {
                    "≥ ${(row.minPercentage * 100).tableText(decimalSeparator)}%"
                }
                rowColumns.add(percentageText)
            }
            sb.append(rowColumns.joinToString("\t")).append("\n")
        }

        return sb.toString().trimEnd('\n')
    }
}
