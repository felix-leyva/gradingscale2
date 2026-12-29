package de.felixlf.gradingscale2.sync.setup

import kotlinx.collections.immutable.ImmutableSet

/** What two scales must agree on to be the same: everything but the ids of the scale and the places in lists. */
internal data class ScaleContent(
    val name: String,
    val totalPoints: Double,
    val sourceShareId: String?,
    val grades: ImmutableSet<GradeContent>,
)
