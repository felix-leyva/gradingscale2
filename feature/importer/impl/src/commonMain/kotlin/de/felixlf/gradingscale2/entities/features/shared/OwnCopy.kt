package de.felixlf.gradingscale2.entities.features.shared

/** The stored item which stands for the previewed share. [importedAt] is null where this device does not know it. */
internal data class OwnCopy(
    val itemId: String,
    val importedAt: Long?,
)
