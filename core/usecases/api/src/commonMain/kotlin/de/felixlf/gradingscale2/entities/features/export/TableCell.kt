package de.felixlf.gradingscale2.entities.features.export

/** Why two kinds: only text which people typed may be mistaken for a formula or a date. */
sealed interface TableCell {
    data class Text(val value: String) : TableCell

    /** Numbers written by the app, with a decimal point. A [SheetTableFormatter] writes the separator of its dialect. */
    data class Formatted(val value: String) : TableCell
}
