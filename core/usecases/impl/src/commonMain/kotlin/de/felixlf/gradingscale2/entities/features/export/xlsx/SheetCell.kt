package de.felixlf.gradingscale2.entities.features.export.xlsx

/** One cell which is written: a number, or else the [shown] text. Not a data class, as it holds names of pupils. */
internal class SheetCell(
    /** What a reader shows, for the width of the column. */
    val shown: String,
    val number: CellNumber?,
    val style: CellStyle,
) {
    /** The text as the shared strings keep it; null for a number. */
    val sharedText: String? = if (number == null) XmlText.cell(shown) else null
}
