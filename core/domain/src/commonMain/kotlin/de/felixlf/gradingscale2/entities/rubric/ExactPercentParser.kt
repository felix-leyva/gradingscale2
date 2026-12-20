package de.felixlf.gradingscale2.entities.rubric

/** Parses the exact percentage typed in the grading sheet, independent of the device locale. */
object ExactPercentParser {
    private const val MAX_PERCENT = 100.0

    /** Built by hand instead of using toDouble alone, which would also accept "1e2", "-1", ".5", "NaN" or "Infinity". */
    private val ACCEPTED = Regex("""\d{1,3}([.,]\d{1,2})?""")

    /**
     * 1–3 digits, optionally one '.' or ',' and one or two decimal digits, 0..100, surrounding blanks ignored ("72,5",
     * "72.5", " 87 "). Capped at two decimals (the board allows any) because the prefill and the "· 72.25%" texts
     * show two: with more, pressing Set again on a prefilled value would silently change it (72.125 → "72.12"). With
     * the cap, parsing the prefill of a parsed value gives the same fraction back.
     */
    fun parse(text: String): ExactPercentInput {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ExactPercentInput.Empty
        if (!ACCEPTED.matches(trimmed)) return ExactPercentInput.Invalid
        val percent = trimmed.replace(',', '.').toDouble()
        return if (percent <= MAX_PERCENT) ExactPercentInput.Valid(percent / MAX_PERCENT) else ExactPercentInput.Invalid
    }
}
