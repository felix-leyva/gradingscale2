package de.felixlf.gradingscale2.entities.sharing

/** Where an imported copy came from, so that the lists can say it after the share has changed or is gone. */
data class ShareOrigin(
    val shareId: ShareId,
    /** ISO 3166-1 alpha-2, upper case. */
    val country: String,
    val city: String?,
    /** Device time in milliseconds. */
    val importedAt: Long,
)
