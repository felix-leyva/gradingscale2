package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/** The stored grade scales and, for those which are copies, the share each came from ([GradeScale.id] to share id). */
data class OwnScales(
    val scales: ImmutableList<GradeScale>,
    val sourceShareIds: ImmutableMap<String, String>,
)
