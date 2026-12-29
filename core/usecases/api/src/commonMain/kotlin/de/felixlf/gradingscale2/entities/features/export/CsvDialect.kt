package de.felixlf.gradingscale2.entities.features.export

/** Excel splits on the system's list separator, so a German and an English device need different files. */
enum class CsvDialect(
    val delimiter: Char,
    val decimalSeparator: Char,
) {
    Semicolon(';', ','),
    Comma(',', '.'),
    ;

    companion object {
        /** A spreadsheet with decimal commas splits columns at semicolons. */
        fun forDecimalSeparator(separator: Char): CsvDialect = if (separator == Semicolon.decimalSeparator) Semicolon else Comma
    }
}
