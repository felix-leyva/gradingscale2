package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList

/** The texts of one criterion on the new levels, and how many of them were joined with another one ([JoinedDescriptor]). */
internal data class MappedCriterion(
    val scope: CriterionScope,
    val descriptors: ImmutableList<Descriptor>,
    val joinedCount: Int,
)
