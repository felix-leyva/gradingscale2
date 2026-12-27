package de.felixlf.gradingscale2.entities.sharing

/** A [NewShare] which passed validation, in the form the server gets it. Made by [SharedRequests.prepare]. */
class PreparedShare internal constructor(
    val id: ShareId,
    val type: SharedType,
    /** Trimmed, blank optional fields left out. */
    val meta: ShareMeta,
    internal val payload: String,
    internal val count: Int,
    internal val levelCount: Int?,
)
