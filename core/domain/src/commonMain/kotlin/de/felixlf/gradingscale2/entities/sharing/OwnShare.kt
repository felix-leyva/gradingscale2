package de.felixlf.gradingscale2.entities.sharing

/** A line of "My shared items": what the current identity shared and which is still online. */
data class OwnShare(
    val id: ShareId,
    val type: SharedType,
    val name: String,
    val country: String,
    val city: String?,
    /** Server time in milliseconds. */
    val createdAt: Long,
    /** Online, but not in search until the owner of the app has looked at it. */
    val waitsForReview: Boolean,
)
