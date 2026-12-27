package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.utils.gradedPercentText

/**
 * RFC 4180 as spreadsheets read it: CRLF after every line, and a leading byte order mark, without which Excel reads the
 * umlauts of a UTF-8 file wrongly.
 */
internal object CsvWriter {
    private const val BYTE_ORDER_MARK = "\uFEFF"
    private const val LINE_END = "\r\n"

    /** Both delimiters in every dialect, so that a text stays one field if the file is opened with the other one. */
    private const val QUOTED_CHARACTERS = ",;\t\"\r\n"

    fun write(lines: List<List<CsvCell>>, dialect: CsvDialect): String =
        lines.joinToString(separator = "", prefix = BYTE_ORDER_MARK) { cells -> line(cells, dialect) + LINE_END }

    private fun line(cells: List<CsvCell>, dialect: CsvDialect): String =
        cells.joinToString(dialect.delimiter.toString()) { cell -> quoted(textOf(cell, dialect)) }

    private fun textOf(cell: CsvCell, dialect: CsvDialect): String = when (cell) {
        is CsvCell.Text -> SpreadsheetTextGuard.guard(cell.value, dialect)
        is CsvCell.Count -> cell.value.toString()
        is CsvCell.Percent -> cell.fraction.gradedPercentText().replace('.', dialect.decimalSeparator)
    }

    private fun quoted(field: String): String {
        val needsQuotes = field.any { it in QUOTED_CHARACTERS } ||
            field.firstOrNull()?.isWhitespace() == true ||
            field.lastOrNull()?.isWhitespace() == true
        return if (needsQuotes) "\"${field.replace("\"", "\"\"")}\"" else field
    }
}
