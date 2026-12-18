package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Copies rubric descriptors across grading scales or level sets by matching each target
 * level's midpoint to the source level covering that percentage (spec §5.4).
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
        return findInSorted(targetLevel, sortSourceLevels(sourceLevels))
    }

    /**
     * Maps non-blank [descriptors] from [sourceLevels] onto [targetLevels] by level midpoint.
     */
    fun mapDescriptors(
        descriptors: ImmutableList<Descriptor>,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
    ): ImmutableList<Descriptor> {
        if (descriptors.isEmpty() || sourceLevels.isEmpty() || targetLevels.isEmpty()) {
            return persistentListOf()
        }

        val sourceKeys = sourceLevels.map { it.key }.toSet()
        val sourceDescriptors = descriptors.filter { it.levelKey in sourceKeys && it.text.isNotBlank() }
        if (sourceDescriptors.isEmpty()) return persistentListOf()

        val sortedSources = sortSourceLevels(sourceLevels)
        val targetToSourceKey = targetLevels.associate { target ->
            target.key to findInSorted(target, sortedSources).key
        }

        return sourceDescriptors
            .groupBy { CriterionScope.from(it) }
            .values
            .flatMap { criterionDescriptors ->
                mapCriterionDescriptors(criterionDescriptors, targetLevels, targetToSourceKey)
            }
            .toImmutableList()
    }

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
     * Maps [existingDescriptors] from [sourceLevels] to [targetLevels] while preserving any
     * criterion that already has entries on [targetLevels], so switching back to a previous scale
     * restores its exact descriptors—including intentionally empty ones (spec §5.4).
     */
    fun mergeMappedDescriptors(
        existingDescriptors: ImmutableList<Descriptor>,
        sourceLevels: ImmutableList<RubricLevel>,
        targetLevels: ImmutableList<RubricLevel>,
    ): ImmutableList<Descriptor> {
        val mapped = mapDescriptors(existingDescriptors, sourceLevels, targetLevels)
        if (mapped.isEmpty()) return existingDescriptors

        val targetKeys = targetLevels.map { it.key }.toSet()
        val alreadyPopulatedScopes = existingDescriptors
            .filter { it.levelKey in targetKeys }
            .map { CriterionScope.from(it) }
            .toSet()

        val additions = mapped.filter { CriterionScope.from(it) !in alreadyPopulatedScopes }
        if (additions.isEmpty()) return existingDescriptors

        return (existingDescriptors + additions).toImmutableList()
    }

    private fun sortSourceLevels(sourceLevels: ImmutableList<RubricLevel>): List<RubricLevel> =
        sourceLevels.sortedWith(
            compareByDescending<RubricLevel> { it.startPercent }.thenByDescending { it.endPercent },
        )

    private fun findInSorted(
        targetLevel: RubricLevel,
        sortedSourceLevels: List<RubricLevel>,
    ): RubricLevel {
        val midpoint = targetLevel.midpoint + WeightMath.EPSILON
        return sortedSourceLevels.firstOrNull { midpoint >= it.startPercent } ?: sortedSourceLevels.last()
    }

    private fun mapCriterionDescriptors(
        criterionDescriptors: List<Descriptor>,
        targetLevels: ImmutableList<RubricLevel>,
        targetToSourceKey: Map<String, String>,
    ): List<Descriptor> {
        val template = criterionDescriptors.first()
        val textBySourceKey = criterionDescriptors
            .distinctBy { it.levelKey }
            .associate { it.levelKey to it.text }
        return targetLevels.mapNotNull { targetLevel ->
            val sourceKey = targetToSourceKey[targetLevel.key] ?: return@mapNotNull null
            val sourceText = textBySourceKey[sourceKey] ?: return@mapNotNull null
            Descriptor(
                rubricId = template.rubricId,
                criterionId = template.criterionId,
                levelKey = targetLevel.key,
                text = sourceText,
            )
        }
    }
}
