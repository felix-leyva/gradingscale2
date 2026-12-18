package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.math.roundToInt

/**
 * Pure functions for resolving rubric levels, generating presets, and validating custom levels.
 */
object Levels {
    const val AUTO_CUSTOM_GRADE_THRESHOLD: Int = 7
    const val MIN_CUSTOM_LEVELS: Int = 2
    val DEFAULT_PRESET: LevelPreset = LevelPreset.FOUR

    /**
     * Defaults to custom levels when the scale exceeds [AUTO_CUSTOM_GRADE_THRESHOLD] grades so
     * wide point scales stay compact for classroom grading (spec §5.4).
     */
    fun defaultModeIsCustom(gradeScale: GradeScale): Boolean =
        gradeScale.sortedGrades.size > AUTO_CUSTOM_GRADE_THRESHOLD

    /**
     * Resolves best-first [RubricLevel]s for [LevelMode.OnePerGrade] from [gradeScale].
     */
    fun forGradeScale(gradeScale: GradeScale): ImmutableList<RubricLevel> {
        val sortedGrades = gradeScale.sortedGrades
        if (sortedGrades.isEmpty()) return persistentListOf()

        // Precompute starts so each upper bound can clamp to at least its own startPercent even
        // when continuous thresholds round to the same integer percent.
        val startPercents = sortedGrades.mapIndexed { index, grade ->
            if (index == sortedGrades.lastIndex) {
                0
            } else {
                (grade.percentage * 100.0).roundToInt().coerceIn(0, 100)
            }
        }

        return sortedGrades.mapIndexed { index, grade ->
            val startPercent = startPercents[index]
            val endPercent = if (index == 0) {
                100
            } else {
                (startPercents[index - 1] - 1).coerceIn(startPercent, 100)
            }
            val rawMidpoint = (startPercent + endPercent) / 200.0
            // Keep non-lowest midpoints at or above the grade's exact threshold so narrow
            // fractional-threshold bands still round-trip to themselves via GradeScale.
            val midpoint = if (index == sortedGrades.lastIndex) {
                rawMidpoint
            } else {
                maxOf(rawMidpoint, grade.percentage)
            }
            RubricLevel(
                key = grade.uuid,
                name = grade.namedGrade,
                startPercent = startPercent,
                endPercent = endPercent,
                grade = grade,
                midpoint = midpoint,
            )
        }.toImmutableList()
    }

    /**
     * Resolves best-first [RubricLevel]s from [levels].
     */
    fun forCustomLevels(levels: ImmutableList<CustomLevel>): ImmutableList<RubricLevel> {
        val clampedStarts = levels.map { it.startPercent.coerceIn(0, 100) }
        return levels.mapIndexed { index, level ->
            val startPercent = clampedStarts[index]
            val endPercent = if (index == 0) {
                100
            } else {
                (clampedStarts[index - 1] - 1).coerceIn(startPercent, 100)
            }
            RubricLevel(
                key = level.id,
                name = level.name,
                startPercent = startPercent,
                endPercent = endPercent,
                grade = null,
            )
        }.toImmutableList()
    }

    /**
     * Resolves the active [RubricLevel]s for [levelMode] and [gradeScale].
     */
    fun forLevelMode(
        levelMode: LevelMode,
        gradeScale: GradeScale,
    ): ImmutableList<RubricLevel> = when (levelMode) {
        is LevelMode.OnePerGrade -> forGradeScale(gradeScale)
        is LevelMode.Custom -> forCustomLevels(levelMode.levels)
    }

    /**
     * Resolves the active [RubricLevel]s for [rubric] and [gradeScale].
     */
    fun forRubric(
        rubric: Rubric,
        gradeScale: GradeScale,
    ): ImmutableList<RubricLevel> = forLevelMode(rubric.levelMode, gradeScale)

    /**
     * Validates custom levels (spec §5.4) and identifies which grades from [gradeScale] each level
     * fully covers or splits.
     */
    fun validateCustomLevels(
        levels: ImmutableList<CustomLevel>,
        gradeScale: GradeScale,
    ): CustomLevelsValidationResult {
        val gradeLevels = forGradeScale(gradeScale)
        val items = levels.mapIndexed { index, level ->
            validateCustomLevelItem(levels, index, level, gradeLevels)
        }.toImmutableList()
        return CustomLevelsValidationResult(
            items = items,
            hasMinimumLevels = levels.size >= MIN_CUSTOM_LEVELS,
        )
    }

    /**
     * Generates a suggested [LevelPreset] grouping [gradeScale]'s distinct percentage thresholds as
     * evenly as possible, with the leading groups absorbing any remainder grades (spec §5.4).
     */
    fun preset(
        gradeScale: GradeScale,
        preset: LevelPreset = DEFAULT_PRESET,
        labelName: (LevelPresetLabel) -> String,
    ): PersistentList<CustomLevel> {
        val gradeLevels = forGradeScale(gradeScale)
        if (gradeLevels.isEmpty()) return persistentListOf()

        val distinctStarts = gradeLevels.map { it.startPercent }.distinct()
        val levelCount = minOf(preset.count, distinctStarts.size)
        val baseGroupSize = distinctStarts.size / levelCount
        val remainderCount = distinctStarts.size % levelCount

        return (0 until levelCount).map { groupIndex ->
            val groupSize = baseGroupSize + if (groupIndex < remainderCount) 1 else 0
            val groupLastIndex = groupIndex * baseGroupSize + minOf(groupIndex, remainderCount) + groupSize - 1
            val id = if (preset == LevelPreset.FOUR) "L${groupIndex + 1}" else "L${groupIndex + 1}-${preset.count}"
            val label = if (groupIndex == levelCount - 1) preset.labels.last() else preset.labels[groupIndex]
            CustomLevel(
                id = id,
                name = labelName(label),
                startPercent = distinctStarts[groupLastIndex],
            )
        }.toPersistentList()
    }

    private fun validateCustomLevelItem(
        levels: ImmutableList<CustomLevel>,
        index: Int,
        level: CustomLevel,
        gradeLevels: ImmutableList<RubricLevel>,
    ): CustomLevelValidationItem {
        val startPercent = level.startPercent
        val endPercent = if (index == 0) 100 else levels[index - 1].startPercent.coerceIn(0, 100) - 1
        val error = validateLevelError(levels, index, startPercent)

        val (fullyCovered, split) = if (error == null && startPercent in 0..endPercent) {
            val full = gradeLevels.filter {
                it.startPercent >= startPercent && it.endPercent <= endPercent
            }.toImmutableList()
            val partial = gradeLevels.filter {
                it.startPercent <= endPercent &&
                    it.endPercent >= startPercent &&
                    !(it.startPercent >= startPercent && it.endPercent <= endPercent)
            }.toImmutableList()
            full to partial
        } else {
            persistentListOf<RubricLevel>() to persistentListOf()
        }

        return CustomLevelValidationItem(
            index = index,
            level = level,
            startPercent = startPercent,
            endPercent = endPercent,
            error = error,
            fullyCoveredGrades = fullyCovered,
            splitGrades = split,
        )
    }

    private fun validateLevelError(
        levels: ImmutableList<CustomLevel>,
        index: Int,
        startPercent: Int,
    ): CustomLevelError? {
        if (index == levels.lastIndex) {
            return if (startPercent != 0) {
                CustomLevelError.LastLevelMustStartAtZero(startPercent)
            } else {
                null
            }
        }
        val belowStart = if (index + 1 == levels.lastIndex) 0 else maxOf(0, levels[index + 1].startPercent)
        return when {
            startPercent > 100 -> CustomLevelError.ExceedsMaximum(100)
            index > 0 && startPercent >= levels[index - 1].startPercent ->
                CustomLevelError.MustStartBelowAbove(levels[index - 1].startPercent)
            belowStart < 100 && startPercent <= belowStart ->
                CustomLevelError.MustStartAboveBelow(belowStart)
            else -> null
        }
    }
}
