package de.felixlf.gradingscale2.entities.sharing

/** A share to publish. Leaving the descriptors out is done by passing a rubric without them. */
data class NewShare(
    val id: ShareId,
    val meta: ShareMeta,
    val content: SharedContent,
)
