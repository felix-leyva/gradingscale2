package de.felixlf.gradingscale2.entities.features.export

/** Writes a table in the forms the app hands over. The [CsvDialect] is that of the device. */
interface SheetTableFormatter {
    /** A complete file. Texts which a spreadsheet would run or convert get a `'` in front. */
    fun csv(table: SheetTable, dialect: CsvDialect): String

    /** For Word and Docs, which run no formulas: texts stay as they are. */
    fun html(table: SheetTable, dialect: CsvDialect): String

    /** The plain text beside [html], also pasted into spreadsheets: texts which start like a formula get a `'`. */
    fun tsv(table: SheetTable, dialect: CsvDialect): String
}
