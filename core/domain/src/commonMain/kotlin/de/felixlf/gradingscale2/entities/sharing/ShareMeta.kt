package de.felixlf.gradingscale2.entities.sharing

/** What the teacher says about a share. All of it is public. */
data class ShareMeta(
    /** ISO 3166-1 alpha-2, upper case. */
    val country: String,
    val name: String,
    val language: String? = null,
    val city: String? = null,
    val subject: String? = null,
    val sharedBy: String? = null,
)
