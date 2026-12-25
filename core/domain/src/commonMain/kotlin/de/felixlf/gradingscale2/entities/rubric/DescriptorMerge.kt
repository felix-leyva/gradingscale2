package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * Result of a move between two sets of levels. [joinedCounts] has one entry per criterion that got texts on the new
 * levels, with the number of texts joined there (0 = only copied). Per criterion, because texts of a criterion that is no
 * leaf any more are moved too, but must not be counted in the message.
 */
data class DescriptorMerge(
    val descriptors: ImmutableList<Descriptor>,
    val joinedCounts: ImmutableMap<String, Int>,
)
