package de.felixlf.gradingscale2.entities.features.export

/*
 * How texts go into a table on the clipboard, shared by all tables of the app.
 */

private val FORMULA_PREFIXES = setOf('=', '+', '-', '@')

/** Only a number of the app follows the device; every sign but a comma gives a point. */
internal fun TableCell.textFor(decimalSeparator: Char): String = when (this) {
    is TableCell.Text, is TableCell.Grade -> text
    is TableCell.Number -> if (decimalSeparator == ',') text.replace('.', ',') else text
}

internal fun String.escapeHtml(): String =
    replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

/** One cell of tab-separated text, which a spreadsheet does not take for a formula. */
internal fun String.sanitizeTsv(): String {
    val cleaned = replace("\t", " ")
        .replace("\r", " ")
        .replace("\n", " ")
    val firstNonWhitespace = cleaned.trimStart().firstOrNull()
    return if (firstNonWhitespace != null && firstNonWhitespace in FORMULA_PREFIXES) "'$cleaned" else cleaned
}
