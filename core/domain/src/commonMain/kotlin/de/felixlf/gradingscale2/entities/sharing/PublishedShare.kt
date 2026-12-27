package de.felixlf.gradingscale2.entities.sharing

/** [waitsForReview]: shared without an account, so it is not found by others until it is approved. */
data class PublishedShare(
    val id: ShareId,
    val waitsForReview: Boolean,
)
