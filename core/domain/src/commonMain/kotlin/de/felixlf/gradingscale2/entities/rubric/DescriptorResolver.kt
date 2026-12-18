package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList

/**
 * Pure resolution and progress helpers for rubric descriptors (spec §5.5).
 */
object DescriptorResolver {
    /**
     * Resolves [descriptorText] for [level], falling back to [RubricLevel.name] when missing or blank.
     */
    fun resolve(
        descriptorText: String?,
        level: RubricLevel,
    ): ResolvedDescriptor = if (descriptorText.isNullOrBlank()) {
        ResolvedDescriptor(text = level.name, isFallback = true)
    } else {
        ResolvedDescriptor(text = descriptorText, isFallback = false)
    }

    /**
     * Finds and resolves the descriptor for [criterionId] and [level] within [descriptors].
     */
    fun resolve(
        descriptors: ImmutableList<Descriptor>,
        criterionId: String,
        level: RubricLevel,
    ): ResolvedDescriptor {
        val match = descriptors.firstOrNull {
            it.criterionId == criterionId && it.levelKey == level.key && it.text.isNotBlank()
        }
        return resolve(match?.text, level)
    }

    /**
     * Counts how many levels in [levels] have a non-blank descriptor for [criterionId].
     */
    fun writtenCount(
        descriptors: ImmutableList<Descriptor>,
        criterionId: String,
        levels: ImmutableList<RubricLevel>,
    ): Int {
        val writtenKeys = descriptors
            .filter { it.criterionId == criterionId && it.text.isNotBlank() }
            .map { it.levelKey }
            .toSet()
        return levels.count { it.key in writtenKeys }
    }
}
