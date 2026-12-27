package de.felixlf.gradingscale2.entities.features.export

private const val CELL_STYLE = "border: 1px solid #999999; padding: 6px 14px; text-align: center;"

/** The look of the grade scale's table (GradeScaleTableHtmlFormatterImpl), so both paste alike. */
internal class SheetTableFormatterImpl : SheetTableFormatter {
    override fun csv(table: SheetTable, dialect: CsvDialect): String = CsvWriter.write(listOf(table.header) + table.rows, dialect)

    override fun html(table: SheetTable, dialect: CsvDialect): String {
        val header = htmlRow(table.header, dialect, tag = "th", rowStyle = "background-color: #f2f2f2;")
        val rows = table.rows.joinToString("") { htmlRow(it, dialect, tag = "td") }
        return "<table border=\"1\" cellpadding=\"6\" cellspacing=\"0\" style=\"border-collapse: collapse; " +
            "font-family: Calibri, Arial, sans-serif; font-size: 11pt; border: 1px solid #999999;\">\n" +
            "<thead>\n$header</thead>\n<tbody>\n$rows</tbody>\n</table>"
    }

    override fun tsv(table: SheetTable, dialect: CsvDialect): String = (listOf(table.header) + table.rows).joinToString("\n") { row ->
        row.joinToString("\t") { cell ->
            when (cell) {
                is TableCell.Text -> cell.value.sanitizeTsv()
                is TableCell.Formatted -> cell.textIn(dialect)
            }
        }
    }

    private fun htmlRow(cells: List<TableCell>, dialect: CsvDialect, tag: String, rowStyle: String = ""): String =
        cells.joinToString(separator = "", prefix = "<tr style=\"$rowStyle\">", postfix = "</tr>\n") { cell ->
            "<$tag style=\"$CELL_STYLE\">${textOf(cell, dialect).escapeHtml()}</$tag>"
        }

    private fun textOf(cell: TableCell, dialect: CsvDialect): String = when (cell) {
        is TableCell.Text -> cell.value
        is TableCell.Formatted -> cell.textIn(dialect)
    }
}
