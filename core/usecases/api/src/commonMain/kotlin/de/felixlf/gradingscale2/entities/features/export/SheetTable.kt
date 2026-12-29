package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.ImmutableList

/** Every row has as many cells as the [header]; a missing value is an empty text. */
data class SheetTable(
    val header: ImmutableList<TableCell>,
    val rows: ImmutableList<ImmutableList<TableCell>>,
)
