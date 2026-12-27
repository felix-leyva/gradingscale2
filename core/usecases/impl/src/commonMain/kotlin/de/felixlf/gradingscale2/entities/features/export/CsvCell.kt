package de.felixlf.gradingscale2.entities.features.export

/** One CSV field before encoding. Text comes from people and is guarded; numbers are formatted by [CsvWriter]. */
internal sealed interface CsvCell {
    data class Text(val value: String) : CsvCell

    data class Count(val value: Int) : CsvCell

    /** A `0.0..1.0` fraction, written as the percent the app shows beside a grade, without the `%` sign. */
    data class Percent(val fraction: Double) : CsvCell
}
