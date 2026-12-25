package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/**
 * Copies rubric descriptors across grading scales or level sets by matching each target
 * level's midpoint to the source level covering that percentage (spec §5.4). A source level that no target took goes to
 * the target covering its own midpoint, so no text is lost (#76).
 */
object DescriptorMapper {
    /**
     * Finds the source level covering [targetLevel]'s midpoint.
     *
     * Compares `midpoint >= startPercent` descending instead of checking inclusive bounds so midpoints that fall
     * into the [Levels.LEVEL_STEP] gap between levels (such as `0.295`) still map. The comparison allows
     * [WeightMath.EPSILON] so a midpoint whose arithmetic lands one ulp below a source start (for example
     * `0.06999999999999999` vs `0.07`) maps to that higher source level.
     */
    fun findSourceLevel(
        targetLevel: RubricLevel,
        sourceLevels: ImmutableList<RubricLevel>,
    ): RubricLevel? {
        if (sourceLevels.isEmpty()) return null
        return findInSorted(targetLevel, sortBestFirst(sourceLevels))
    }

    /**
     * Maps non-blank [descriptors] from [sourceLevels] onto [targetLevels] by level midpoint. Every one of them reaches at
     * least one target; several texts in one cell are joined from the better to the weaker level.
     */
    fun mapDescriptors(
        descriptors: ImmutableList<Descriptor>,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
    ): ImmutableList<Descriptor> =
        mapCriteria(descriptors, sourceLevels, targetLevels).flatMap { it.descriptors }.toImmutableList()

    /**
     * Maps [descriptors] between [fromScale] and [toScale] using `LevelMode.OnePerGrade`.
     */
    fun mapToScale(
        descriptors: ImmutableList<Descriptor>,
        fromScale: GradeScale,
        toScale: GradeScale,
    ): ImmutableList<Descriptor> = mapDescriptors(
        descriptors = descriptors,
        sourceLevels = Levels.forGradeScale(fromScale),
        targetLevels = Levels.forGradeScale(toScale),
    )

    /**
     * Maps [existingDescriptors] from [sourceLevels] to [targetLevels] while preserving any criterion that already has texts
     * on [targetLevels], so switching back to a previous scale restores its exact descriptors, including the cells that were
     * left empty beside them (spec §5.4). A criterion with only blank entries there has nothing to restore: it gets its
     * texts like a new one, also when a teacher had cleared all copies, because a text that is there again is safer than one
     * that is missing without a message. Copies on [sourceLevels] that nobody edited are removed ([UntouchedCopies]).
     */
    fun mergeMappedDescriptors(
        existingDescriptors: ImmutableList<Descriptor>,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
    ): DescriptorMerge {
        val targetKeys = targetLevels.keys()
        val writtenScopes = existingDescriptors
            .filter { it.levelKey in targetKeys && it.text.isNotBlank() }
            .map { CriterionScope.from(it) }
            .toSet()
        val additions = mapCriteria(existingDescriptors, sourceLevels, targetLevels).filter { it.scope !in writtenScopes }
        val kept = UntouchedCopies.removeFrom(existingDescriptors, leftLevels = sourceLevels, shownLevels = targetLevels)
        return DescriptorMerge(
            descriptors = if (additions.isEmpty()) kept else kept.withAdditions(additions, targetKeys),
            joinedCounts = additions.associate { it.descriptors.first().criterionId to it.joinedCount }.toImmutableMap(),
        )
    }

    /** The blank entries of these criteria go: one of them would come before the text in the same cell. */
    private fun ImmutableList<Descriptor>.withAdditions(
        additions: List<MappedCriterion>,
        targetKeys: Set<String>,
    ): ImmutableList<Descriptor> {
        val addedScopes = additions.map { it.scope }.toSet()
        val withoutBlanks = filterNot { it.levelKey in targetKeys && it.text.isBlank() && CriterionScope.from(it) in addedScopes }
        return (withoutBlanks + additions.flatMap { it.descriptors }).toImmutableList()
    }

    private fun List<RubricLevel>.keys(): Set<String> = map { it.key }.toSet()

    internal fun mapCriteria(
        descriptors: ImmutableList<Descriptor>,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
    ): List<MappedCriterion> {
        if (sourceLevels.isEmpty() || targetLevels.isEmpty()) return emptyList()
        val sourceKeys = sourceLevels.keys()
        val sourceKeysByTarget = sourceKeysByTarget(sourceLevels, targetLevels)
        return descriptors
            .filter { it.levelKey in sourceKeys && it.text.isNotBlank() }
            .groupBy { CriterionScope.from(it) }
            .map { (scope, criterionDescriptors) -> mapCriterion(scope, criterionDescriptors, sourceKeysByTarget) }
    }

    /** Decided on the levels, not on the texts: a target whose own source level has no text gets the texts nobody took. */
    private fun sourceKeysByTarget(
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
    ): Map<String, List<String>> {
        val sortedSources = sortBestFirst(sourceLevels)
        val sortedTargets = sortBestFirst(targetLevels)
        val ownSourceKeys = targetLevels.associate { target -> target.key to findInSorted(target, sortedSources).key }
        val takenKeys = ownSourceKeys.values.toSet()
        val targetKeysOfUntaken = sortedSources
            .filter { it.key !in takenKeys }
            .associate { source -> source.key to findInSorted(source, sortedTargets).key }
        return ownSourceKeys.mapValues { (targetKey, ownSourceKey) ->
            sortedSources.map { it.key }.filter { it == ownSourceKey || targetKeysOfUntaken[it] == targetKey }
        }
    }

    private fun mapCriterion(
        scope: CriterionScope,
        criterionDescriptors: List<Descriptor>,
        sourceKeysByTarget: Map<String, List<String>>,
    ): MappedCriterion {
        val template = criterionDescriptors.first()
        val textBySourceKey = criterionDescriptors
            .distinctBy { it.levelKey }
            .associate { it.levelKey to it.text }
        val joinedByTarget = sourceKeysByTarget
            .mapValues { (_, sourceKeys) -> sourceKeys.mapNotNull { textBySourceKey[it] } }
            .filterValues { it.isNotEmpty() }
            .mapValues { (_, texts) -> DescriptorJoiner.join(texts) }
        return MappedCriterion(
            scope = scope,
            descriptors = joinedByTarget.map { (targetKey, joined) -> template.copy(levelKey = targetKey, text = joined.text) }
                .toImmutableList(),
            joinedCount = joinedByTarget.values.sumOf { it.joinedCount },
        )
    }

    private fun sortBestFirst(levels: ImmutableList<RubricLevel>): List<RubricLevel> =
        levels.sortedWith(
            compareByDescending<RubricLevel> { it.startPercent }.thenByDescending { it.endPercent },
        )

    private fun findInSorted(
        level: RubricLevel,
        sortedLevels: List<RubricLevel>,
    ): RubricLevel {
        val midpoint = level.midpoint + WeightMath.EPSILON
        return sortedLevels.firstOrNull { midpoint >= it.startPercent } ?: sortedLevels.last()
    }
}
