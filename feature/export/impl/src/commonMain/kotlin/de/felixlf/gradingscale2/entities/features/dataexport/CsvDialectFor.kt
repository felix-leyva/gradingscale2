package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.CsvDialect

/** A spreadsheet with decimal commas splits columns at semicolons. */
internal fun csvDialectFor(decimalSeparator: Char): CsvDialect =
    if (decimalSeparator == CsvDialect.Semicolon.decimalSeparator) CsvDialect.Semicolon else CsvDialect.Comma
