package de.felixlf.gradingscale2.entities.features.export

/**
 * No more padding left and right than `cellpadding`: LibreOffice Writer sizes a pasted column from its text plus
 * `cellpadding` and then applies the padding inside it, so a wider one takes the room from the words and breaks them.
 */
private const val CELL_STYLE = "border: 1px solid #999999; padding: 6px; text-align: center;"

/** The look of the grade scale's table (GradeScaleTableHtmlFormatterImpl), so both paste alike. */
internal class SheetTableFormatterImpl : SheetTableFormatter {
    override fun html(table: SheetTable, decimalSeparator: Char): String {
        val header = htmlRow(table.header, decimalSeparator, tag = "th", rowStyle = "background-color: #f2f2f2;")
        val rows = table.rows.joinToString("") { htmlRow(it, decimalSeparator, tag = "td") }
        return "<table border=\"1\" cellpadding=\"6\" cellspacing=\"0\" style=\"border-collapse: collapse; " +
            "font-family: Calibri, Arial, sans-serif; font-size: 11pt; border: 1px solid #999999;\">\n" +
            "<thead>\n$header</thead>\n<tbody>\n$rows</tbody>\n</table>"
    }

    override fun tsv(table: SheetTable, decimalSeparator: Char): String =
        (listOf(table.header) + table.rows).joinToString("\n") { row ->
            row.joinToString("\t") { tsvText(it, decimalSeparator) }
        }

    /** What the teacher typed is guarded, also a grade: the clipboard has no cell types. */
    private fun tsvText(cell: TableCell, decimalSeparator: Char): String = when (cell) {
        is TableCell.Text, is TableCell.Grade -> cell.text.sanitizeTsv()
        is TableCell.Number -> cell.textFor(decimalSeparator)
    }

    private fun htmlRow(cells: List<TableCell>, decimalSeparator: Char, tag: String, rowStyle: String = ""): String =
        cells.joinToString(separator = "", prefix = "<tr style=\"$rowStyle\">", postfix = "</tr>\n") { cell ->
            "<$tag style=\"$CELL_STYLE\">${cell.textFor(decimalSeparator).escapeHtml()}</$tag>"
        }
}
