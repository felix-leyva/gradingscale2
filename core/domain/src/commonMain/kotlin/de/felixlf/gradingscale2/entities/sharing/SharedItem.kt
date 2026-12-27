package de.felixlf.gradingscale2.entities.sharing

data class SharedItem(
    val id: ShareId,
    val meta: ShareMeta,
    val content: SharedContent,
    /** Server time in milliseconds. */
    val createdAt: Long,
    val listed: Boolean,
)
