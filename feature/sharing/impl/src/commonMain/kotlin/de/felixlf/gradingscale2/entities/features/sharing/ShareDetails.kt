package de.felixlf.gradingscale2.entities.features.sharing

/** What the teacher typed. Everything here may become public. */
internal data class ShareDetails(
    val name: String = "",
    /** ISO 3166-1 alpha-2; null while nothing is chosen. */
    val country: String? = null,
    val city: String = "",
    /** Rubrics only. */
    val subject: String = "",
    /** Never filled in by the app: without the teacher's words a share has no author. */
    val sharedBy: String = "",
    /** Rubrics only. */
    val includeDescriptors: Boolean = true,
)
