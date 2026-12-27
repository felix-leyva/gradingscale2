package de.felixlf.gradingscale2.entities.features.export

/**
 * Keeps a spreadsheet from running or converting a stored text: a `'` in front makes it read as text.
 *
 * Formulas are always caught. Conversions are caught only for the shapes listed here: numbers with a trailing sign,
 * numeric dates and times, fractions, percents, exponent forms, digits written with the separator which is not the
 * dialect's decimal separator, and a day followed by a German or English month name. Others stay as they are, among them
 * leading zeros, currency amounts, `TRUE`, month-first dates and month names of other languages.
 */
internal object SpreadsheetTextGuard {
    private const val FORMULA_TRIGGERS = "=+\\-@＝＋－＠"

    /**
     * A file opened with the other delimiter splits inside a text, and what follows the split starts a cell of its own.
     * Quotes are skipped too, because a spreadsheet drops them from the start of such a cell.
     */
    private val triggerAfterDelimiter = Regex("([,;\\t\\r\\n][ \\u00A0\"]*)([$FORMULA_TRIGGERS])")
    private val formulaStart = Regex("[$FORMULA_TRIGGERS]")

    private const val MONTH_NAMES =
        "jan(uar|uary)?|jän(ner)?|feb(ruar|ruary)?|mär(z)?|mrz|mar(ch)?|apr(il)?|mai|may|jun[ie]?|jul[iy]?|" +
            "aug(ust)?|sep(t|tember)?|o[kc]t(ober)?|nov(ember)?|de[zc](ember)?"

    /** Texts which a spreadsheet of either dialect would turn into another value. */
    private val convertedShapes = listOf(
        Regex("\\d[\\d.,]*[+\\-]"), // "3-" becomes -3
        Regex("\\d+([\\-/:]\\d+)+"), // dates and times: 1-2, 9/1, 8:30
        Regex("\\d+\\.\\d+\\.\\d*"), // dates: 1.2. and 1.2.2026
        Regex("(\\d+([.,]\\d*)?|[.,]\\d+)[eE][+\\-]?\\d+"), // exponents: 1E5
        Regex("\\d+[ \\u00A0]+\\d+/\\d+"), // fractions: 1 1/2
        Regex("[.,]?\\d[\\d.,]*[ \\u00A0]*%"), // percents: 50%
        // dates: 1. Mai, 1-Jan; the whole text only, so that "1. Klausur" stays
        Regex("\\d{1,2}(\\. ?|[ \\-/])($MONTH_NAMES)\\.?([ \\-/]?\\d{2,4})?", RegexOption.IGNORE_CASE),
    )

    /** `1.3` is a date for a spreadsheet with decimal commas, and `1,000` a thousand for one with decimal points. */
    private val foreignSeparatorShapes = CsvDialect.entries.associateWith { dialect ->
        val foreign = if (dialect.decimalSeparator == ',') '.' else ','
        Regex("\\d*([$foreign]\\d+)+([${dialect.decimalSeparator}]\\d+)?")
    }

    fun guard(text: String, dialect: CsvDialect): String {
        val inner = triggerAfterDelimiter.replace(text) { match -> "${match.groupValues[1]}'${match.groupValues[2]}" }
        return if (needsPrefix(text, dialect)) "'$inner" else inner
    }

    private fun needsPrefix(text: String, dialect: CsvDialect): Boolean {
        if (text.startsWith('\t') || text.startsWith('\r')) return true
        val trimmed = text.trim()
        return formulaStart.matchesAt(trimmed, 0) ||
            convertedShapes.any { it.matches(trimmed) } ||
            foreignSeparatorShapes.getValue(dialect).matches(trimmed)
    }
}
