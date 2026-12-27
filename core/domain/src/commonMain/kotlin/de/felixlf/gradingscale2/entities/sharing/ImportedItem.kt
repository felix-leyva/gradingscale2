package de.felixlf.gradingscale2.entities.sharing

/** A stored grade scale or rubric which was copied from a share. */
data class ImportedItem(
    val type: SharedType,
    val itemId: String,
    val shareId: String,
    /** Null when this device did not import it itself, as after a sync; then [city] and [importedAt] are null too. */
    val country: String?,
    val city: String?,
    val importedAt: Long?,
)
