package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf

/**
 * Decides [ScaleChangeOutcome] from the merge that made the new draft, so the outcome always describes that draft. Only
 * leaf criteria count, because no other text is shown. In a mix restored comes first: only there a text goes out of sight,
 * the one that was written on the levels that are left. Joined and copied texts are all still on the screen.
 */
internal object ScaleChangeClassifier {
    /** [sourceLevels] is empty when the old levels are not known or did not exist yet. */
    fun classify(
        merge: DescriptorMerge,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
        leafIds: ImmutableSet<String>,
    ): ScaleChangeOutcome {
        val leafJoinedCounts = merge.joinedCounts.filterKeys { it in leafIds }.values
        val joinedCount = leafJoinedCounts.sum()
        return when {
            hasEarlierTextOnNewKey(merge, sourceLevels, targetLevels, leafIds) -> ScaleChangeOutcome.DescriptorsRestored
            joinedCount > 0 -> ScaleChangeOutcome.DescriptorsJoined(joinedCount)
            leafJoinedCounts.isNotEmpty() -> ScaleChangeOutcome.DescriptorsCopied
            else -> ScaleChangeOutcome.NoDescriptors
        }
    }

    /** For a merge of [DescriptorGatherer], which puts every text into the best, so the first, of the [targetLevels]. */
    fun classifyGathered(
        merge: DescriptorMerge,
        targetLevels: ImmutableList<RubricLevel>,
        leafIds: ImmutableSet<String>,
    ): ScaleChangeOutcome = if (merge.joinedCounts.keys.any { it in leafIds }) {
        ScaleChangeOutcome.DescriptorsGathered(targetLevels.first().name)
    } else {
        classify(merge, sourceLevels = persistentListOf(), targetLevels, leafIds)
    }

    /**
     * Not the texts that this merge just wrote. Texts on a key that both sides have never went away (a level was added or
     * removed), so they are not "back" either.
     */
    private fun hasEarlierTextOnNewKey(
        merge: DescriptorMerge,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
        leafIds: ImmutableSet<String>,
    ): Boolean {
        val newKeys = targetLevels.map { it.key }.toSet() - sourceLevels.map { it.key }.toSet()
        val unmappedLeafIds = leafIds - merge.joinedCounts.keys
        return merge.descriptors.any { it.text.isNotBlank() && it.levelKey in newKeys && it.criterionId in unmappedLeafIds }
    }
}
