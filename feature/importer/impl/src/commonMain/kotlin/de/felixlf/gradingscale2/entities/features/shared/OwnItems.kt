package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import kotlinx.collections.immutable.ImmutableList

/** What is stored on the device and matters to a preview. */
internal data class OwnItems(
    val imported: ImmutableList<ImportedItem>,
    val scales: ImmutableList<GradeScale>,
)
