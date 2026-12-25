package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/**
 * For texts whose old levels nobody knows any more, because their scale was deleted before its levels were kept (#76). They
 * hold only random grade ids, so no order can be found; in one visible cell the teacher can still read and move them.
 */
internal object DescriptorGatherer {
    /** A criterion that already has texts on [targetLevels] stays as it is: its other entries are of an older scale. */
    fun gather(
        existingDescriptors: ImmutableList<Descriptor>,
        targetLevels: ImmutableList<RubricLevel>,
    ): DescriptorMerge {
        val bestLevel = targetLevels.firstOrNull() ?: return DescriptorMerge(existingDescriptors, persistentMapOf())
        val targetKeys = targetLevels.map { it.key }.toSet()
        val lostTexts = existingDescriptors
            .filter { it.text.isNotBlank() }
            .groupBy { CriterionScope.from(it) }
            .filterValues { texts -> texts.none { it.levelKey in targetKeys } }
        val joined = lostTexts.mapValues { (_, texts) -> DescriptorJoiner.join(texts.distinctBy { it.levelKey }.map { it.text }) }
        val gathered = lostTexts.map { (scope, texts) ->
            texts.first().copy(levelKey = bestLevel.key, text = joined.getValue(scope).text)
        }
        // A blank entry in that cell would come before the text.
        val kept = existingDescriptors.filterNot { it.levelKey == bestLevel.key && CriterionScope.from(it) in lostTexts }
        return DescriptorMerge(
            descriptors = (kept + gathered).toImmutableList(),
            joinedCounts = lostTexts.map { (scope, texts) -> texts.first().criterionId to joined.getValue(scope).joinedCount }
                .toMap()
                .toImmutableMap(),
        )
    }
}
