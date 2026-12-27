package de.felixlf.gradingscale2.entities.sharing

/** [waitsForReview]: shared without a confirmed account, so it is not found by others until it is approved. */
data class PublishedShare(
    val id: ShareId,
    val waitsForReview: Boolean,
)
