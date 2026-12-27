package de.felixlf.gradingscale2.network.sharing

/** Who a request acts as, read from the token which sends it. Not a data class: the token stays out of `toString()`. */
internal class SharingIdentity(
    val token: String,
    val uid: String,
    val isAccount: Boolean,
    /** An anonymous session: the rules keep its shares out of search until they are reviewed. */
    val waitsForReview: Boolean,
)
