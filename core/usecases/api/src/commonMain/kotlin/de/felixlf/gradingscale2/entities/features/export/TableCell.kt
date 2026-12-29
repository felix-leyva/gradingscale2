package de.felixlf.gradingscale2.entities.features.export

/** Why three kinds: only the kind says whether a spreadsheet may calculate with what is written. */
sealed interface TableCell {
    /** What the preview shows, with a decimal point in numbers of the app. */
    val text: String

    /** Never a number in a file, whatever it looks like: names, column titles, ranges. */
    data class Text(override val text: String) : TableCell

    /** The name of a grade or level as the teacher typed it. A workbook makes a number of a plain one ("2", "1,3"). */
    data class Grade(override val text: String) : TableCell

    /** Written by the app. [value] has a decimal point; [text] gets "≥ " in front and "%" behind if asked. */
    data class Number(
        val value: String,
        val isMinimum: Boolean = false,
        val isPercent: Boolean = false,
    ) : TableCell {
        init {
            require(PLAIN_DECIMAL.matches(value)) { "not a plain decimal number" }
        }

        override val text: String = (if (isMinimum) "≥ " else "") + value + (if (isPercent) "%" else "")

        private companion object {
            /** No exponent and no grouping: a file format takes the value as it is written here. */
            val PLAIN_DECIMAL = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?")
        }
    }
}
