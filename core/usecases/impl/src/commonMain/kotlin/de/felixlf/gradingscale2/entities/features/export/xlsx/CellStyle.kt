package de.felixlf.gradingscale2.entities.features.export.xlsx

/** How a written cell looks. The first column stands left, all others are centred, so that "2" and "2+" stay under each other. */
internal data class CellStyle(
    /** Null = General. */
    val numberFormat: String?,
    val isCentred: Boolean,
    val isBold: Boolean,
)
