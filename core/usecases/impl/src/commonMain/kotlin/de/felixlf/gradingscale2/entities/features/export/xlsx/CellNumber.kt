package de.felixlf.gradingscale2.entities.features.export.xlsx

import de.felixlf.gradingscale2.entities.features.export.TableCell

/** A cell as a number in a workbook: [value] with a decimal point, [format] null for General. */
internal data class CellNumber(
    val value: String,
    val format: String?,
) {
    companion object {
        /** No third decimal, as "1.000" may be a thousand, and no leading zero, which a number would lose. */
        private val PLAIN_GRADE = Regex("(0|[1-9][0-9]{0,8})([.,][0-9]{1,2})?")

        /** Null = the cell is a text. */
        fun of(cell: TableCell): CellNumber? = when (cell) {
            is TableCell.Text -> null
            is TableCell.Grade -> cell.text.takeIf { PLAIN_GRADE.matches(it) }?.let { ofGrade(it.replace(',', '.')) }
            is TableCell.Number -> ofNumber(cell)
        }

        /** A trailing zero stays in sight, so "1.0" looks as typed and still counts in an average. */
        private fun ofGrade(value: String): CellNumber =
            CellNumber(value, format = decimalFormat(value).takeIf { '.' in value && value.endsWith('0') })

        private fun ofNumber(number: TableCell.Number): CellNumber {
            if (!number.isMinimum && !number.isPercent) return CellNumber(number.value, format = null)
            val prefix = if (number.isMinimum) "\"≥ \"" else ""
            val suffix = if (number.isPercent) "%" else ""
            return CellNumber(
                value = if (number.isPercent) hundredth(number.value) else number.value,
                format = prefix + decimalFormat(number.value) + suffix,
            )
        }

        /** As many decimals as [value] shows. */
        private fun decimalFormat(value: String): String {
            val decimals = value.substringAfter('.', missingDelimiterValue = "").length
            return if (decimals == 0) "0" else "0." + "0".repeat(decimals)
        }

        /** A percent cell holds the fraction. The point is moved in the text, as a division would add digits of its own. */
        private fun hundredth(percent: String): String {
            val digits = percent.removePrefix("-")
            val whole = digits.substringBefore('.').padStart(3, '0')
            val decimals = digits.substringAfter('.', missingDelimiterValue = "")
            val shiftedWhole = whole.dropLast(2).trimStart('0').ifEmpty { "0" }
            val shiftedDecimals = (whole.takeLast(2) + decimals).trimEnd('0')
            val sign = if (percent.startsWith('-')) "-" else ""
            return sign + if (shiftedDecimals.isEmpty()) shiftedWhole else "$shiftedWhole.$shiftedDecimals"
        }
    }
}
