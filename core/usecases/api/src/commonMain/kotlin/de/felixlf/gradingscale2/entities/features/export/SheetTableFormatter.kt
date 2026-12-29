package de.felixlf.gradingscale2.entities.features.export

/** Writes a table for the clipboard, with the decimal separator of the device in the numbers of the app. */
interface SheetTableFormatter {
    /** For Word and Docs, which run no formulas: texts stay as they are. */
    fun html(table: SheetTable, decimalSeparator: Char): String

    /** The plain text beside [html], also pasted into spreadsheets: texts which start like a formula get a `'`. */
    fun tsv(table: SheetTable, decimalSeparator: Char): String
}
