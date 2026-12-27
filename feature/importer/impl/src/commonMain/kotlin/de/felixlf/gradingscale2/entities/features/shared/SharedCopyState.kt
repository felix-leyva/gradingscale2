package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedError

/** What the teacher has of a previewed item, and how its import goes. */
internal data class SharedCopyState(
    /** Null if the teacher does not have the item yet. */
    val own: OwnCopy? = null,
    /** A rubric whose grade scale is there already, so that the import adds none. */
    val reusesScale: Boolean = false,
    val isImporting: Boolean = false,
    /** False while any item is being imported: only one runs at a time. */
    val canImport: Boolean = true,
    val error: ImportSharedError? = null,
)
