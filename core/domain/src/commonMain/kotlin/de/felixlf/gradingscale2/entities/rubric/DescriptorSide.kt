package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet

/**
 * One version of a rubric as [DescriptorThreeWayMerge] sees it. [levelKeys] is null when its levels are unknown.
 * [hasDiscardedLevels] says that this version changed its levels and the merge did not take that change.
 */
internal class DescriptorSide(
    val leafCriterionIds: ImmutableSet<String>,
    val levelKeys: ImmutableSet<String>?,
    /**
     * Which levels this version means, also when nobody can name them: the scale of "one per grade", null for own levels.
     * Keys of two different sources never mean the same level, so a text can be told to be foreign without knowing either.
     */
    val levelSource: String?,
    val texts: ImmutableMap<DescriptorCell, String>,
    private val hasDiscardedLevels: Boolean,
) {
    /** The levels with a text, known or not. */
    val usedLevelKeys: ImmutableSet<String> = texts.keys.map { it.levelKey }.toImmutableSet()

    /**
     * The text this side stands for. When the side removed the whole criterion or level of [cell], the missing text is no
     * decision about this text: it counts as unchanged, so it survives if the other side's structure wins.
     */
    fun textOf(cell: DescriptorCell, base: DescriptorSide): String? =
        texts[cell] ?: base.texts[cell]?.takeIf { removedPlaceOf(cell, base) }

    private fun removedPlaceOf(cell: DescriptorCell, base: DescriptorSide): Boolean {
        val removedCriterion = cell.criterionId in base.leafCriterionIds && cell.criterionId !in leafCriterionIds
        val removedLevel = base.hasLevel(cell.levelKey) && !hasLevel(cell.levelKey)
        return removedCriterion || removedLevel
    }

    /** Unknown levels may be any, except when they were discarded: then none of the base texts was left out on purpose. */
    private fun hasLevel(levelKey: String): Boolean = levelKeys?.contains(levelKey) ?: !hasDiscardedLevels

    companion object {
        fun of(
            rubric: Rubric,
            base: Rubric,
            merged: Rubric,
            gradeScales: ImmutableList<GradeScale>,
        ): DescriptorSide {
            val levels = RubricLevelsPart.of(rubric)
            return DescriptorSide(
                leafCriterionIds = rubric.leafCriterionIds,
                levelKeys = levelKeysOf(rubric, gradeScales),
                levelSource = rubric.gradeScaleId.takeIf { rubric.levelMode == LevelMode.OnePerGrade },
                texts = rubric.descriptors.associate { DescriptorCell(it.criterionId, it.levelKey) to it.text }.toImmutableMap(),
                hasDiscardedLevels = levels != RubricLevelsPart.of(base) && levels != RubricLevelsPart.of(merged),
            )
        }

        private fun levelKeysOf(rubric: Rubric, gradeScales: ImmutableList<GradeScale>): ImmutableSet<String>? {
            val keys = when (val levelMode = rubric.levelMode) {
                is LevelMode.Custom -> levelMode.levels.map { it.id }
                LevelMode.OnePerGrade -> rubric.deletedScaleLevels.map { it.id }.ifEmpty {
                    gradeScales.firstOrNull { it.id == rubric.gradeScaleId }?.grades?.map { it.uuid }.orEmpty()
                }
            }
            return keys.toImmutableSet().takeIf { it.isNotEmpty() }
        }
    }
}
