package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Copies that nobody edited say nothing new. Without them the next visit of their levels creates them again from the texts
 * as they are then, instead of showing the ones of the first visit.
 */
internal object UntouchedCopies {
    /**
     * [leftLevels] hold untouched copies of a criterion when mapping [shownLevels] back gives exactly its entries there. Not
     * for sets that share keys (a level was added or removed): there the old entries are the ones that are still shown.
     */
    fun removeFrom(
        descriptors: ImmutableList<Descriptor>,
        leftLevels: ImmutableList<RubricLevel>,
        shownLevels: ImmutableList<RubricLevel>,
    ): ImmutableList<Descriptor> {
        val leftKeys = leftLevels.map { it.key }.toSet()
        if (shownLevels.any { it.key in leftKeys }) return descriptors
        val entriesLeft = descriptors.filter { it.levelKey in leftKeys }.groupBy { CriterionScope.from(it) }
        val untouchedScopes = DescriptorMapper.mapCriteria(descriptors, shownLevels, leftLevels)
            .filter { copy -> entriesLeft[copy.scope]?.isSameAs(copy.descriptors) == true }
            .map { it.scope }
            .toSet()
        if (untouchedScopes.isEmpty()) return descriptors
        return descriptors.filterNot { it.levelKey in leftKeys && CriterionScope.from(it) in untouchedScopes }.toImmutableList()
    }

    private fun List<Descriptor>.isSameAs(other: List<Descriptor>): Boolean = size == other.size && toSet() == other.toSet()
}
