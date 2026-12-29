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

    /** One percentage point: the inclusive gap between adjacent levels required by spec §6. */
    const val LEVEL_STEP: Double = 0.01
    private const val HUNDREDTHS: Int = 100
    val DEFAULT_PRESET: LevelPreset = LevelPreset.FOUR

    /**
     * Defaults to custom levels when the scale exceeds [AUTO_CUSTOM_GRADE_THRESHOLD] grades so
     * wide point scales stay compact for classroom grading (spec §5.4).
     */
    fun defaultModeIsCustom(gradeScale: GradeScale): Boolean =
        gradeScale.sortedGrades.size > AUTO_CUSTOM_GRADE_THRESHOLD

    /**
     * Resolves best-first [RubricLevel]s for [LevelMode.OnePerGrade] from [gradeScale].
     *
     * Thresholds are quantized to whole percents (spec §6) and computed in integer hundredths before dividing, so
     * starts, ends and midpoints are bit-identical to the former integer-percent levels.
     */
    fun forGradeScale(gradeScale: GradeScale): ImmutableList<RubricLevel> {
        val sortedGrades = gradeScale.sortedGrades
        if (sortedGrades.isEmpty()) return persistentListOf()

        // Precompute starts so each upper bound can clamp to at least its own start even
        // when continuous thresholds round to the same integer percent.
        val startHundredths = sortedGrades.mapIndexed { index, grade ->
            if (index == sortedGrades.lastIndex) {
                0
            } else {
                hundredthsOf(grade.percentage)
            }
        }

        return sortedGrades.mapIndexed { index, grade ->
            val startHundredth = startHundredths[index]
            val endHundredth = if (index == 0) {
                HUNDREDTHS
            } else {
                (startHundredths[index - 1] - 1).coerceIn(startHundredth, HUNDREDTHS)
            }
            val rawMidpoint = (startHundredth + endHundredth) / (2.0 * HUNDREDTHS)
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
                startPercent = startHundredth / HUNDREDTHS.toDouble(),
                endPercent = endHundredth / HUNDREDTHS.toDouble(),
                grade = grade,
                midpoint = midpoint,
            )
        }.toImmutableList()
    }

    /**
     * Resolves best-first [RubricLevel]s from [levels]. Starts are clamped to `0.0..1.0` so out-of-range user input
     * still resolves; [validateCustomLevels] reports it.
     */
    fun forCustomLevels(levels: ImmutableList<CustomLevel>): ImmutableList<RubricLevel> {
        val clampedStarts = levels.map { it.startPercent.coerceIn(0.0, 1.0) }
        return levels.mapIndexed { index, level ->
            val startPercent = clampedStarts[index]
            RubricLevel(
                key = level.id,
                name = level.name,
                startPercent = startPercent,
                endPercent = customLevelEnd(startPercent, if (index == 0) null else clampedStarts[index - 1]),
                grade = null,
            )
        }.toImmutableList()
    }

    /**
     * Inclusive upper bound of a custom level: `1.0` for the top level, else `(aboveStart − LEVEL_STEP)` coerced into
     * `start..1.0`. Shared by [forCustomLevels] and [CustomLevelValidator] so validation never sees a range that
     * resolution would not produce.
     *
     * The coercion matters because `h/100 − 0.01 < (h−1)/100` for h ∈ {3, 6, 15, 18, 21, 24, 29, 35, 41, 47, 57, 69,
     * 82, 94} (e.g. `0.29 − 0.01 = 0.27999999999999997`): without it, `[0.8, 0.29, 0.28, 0.0]` would give index 2
     * `end < start`. It never raises an end, so `0.35 − 0.01 = 0.33999999999999997` stays as is (coverage checks
     * absorb that ulp with [WeightMath.EPSILON]).
     *
     * Callers must pass [start] (and [aboveStart]) already clamped to `0.0..1.0`: an unclamped start above `1.0`
     * would make the coercion range empty, so it is rejected as a programmer error.
     */
    internal fun customLevelEnd(start: Double, aboveStart: Double?): Double {
        require(start in 0.0..1.0) { "start must be clamped to 0.0..1.0 before resolving its end, was $start" }
        return if (aboveStart == null) 1.0 else (aboveStart - LEVEL_STEP).coerceIn(start, 1.0)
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
     * The grades of [gradeScale] in the form that can be stored without it (Rubric.deletedScaleLevels), best first. The starts
     * are the exact thresholds, not the whole percents of the levels: a restored scale has to grade as the deleted one did.
     */
    fun copyOf(gradeScale: GradeScale): PersistentList<CustomLevel> = gradeScale.sortedGrades
        .map { grade -> CustomLevel(id = grade.uuid, name = grade.namedGrade, startPercent = grade.percentage) }
        .toPersistentList()

    /**
     * The levels that a rubric had on the scale of [copy], in whole percents as [forGradeScale] gives them. Copies of versions
     * before #328 are stored that way and stay as they are.
     */
    fun fromCopy(copy: ImmutableList<CustomLevel>): ImmutableList<RubricLevel> =
        forCustomLevels(withWholePercents(copy))

    /** [copy] as versions before #328 stored it: whole percents, and the last level starts at 0. */
    internal fun withWholePercents(copy: ImmutableList<CustomLevel>): ImmutableList<CustomLevel> = copy
        .mapIndexed { index, level ->
            level.copy(startPercent = if (index == copy.lastIndex) 0.0 else hundredthsOf(level.startPercent) / HUNDREDTHS.toDouble())
        }
        .toImmutableList()

    private fun hundredthsOf(percentage: Double): Int = (percentage * HUNDREDTHS).roundToInt().coerceIn(0, HUNDREDTHS)

    /**
     * Validates custom levels (spec §5.4) and identifies which grades from [gradeScale] each level
     * fully covers or splits.
     */
    fun validateCustomLevels(
        levels: ImmutableList<CustomLevel>,
        gradeScale: GradeScale,
    ): CustomLevelsValidationResult {
        val gradeLevels = forGradeScale(gradeScale)
        val items = levels.indices.map { index ->
            CustomLevelValidator.validateItem(levels, index, gradeLevels)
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
            val id = presetLevelId(groupIndex + 1, levelCount)
            val label = if (groupIndex == levelCount - 1) preset.labels.last() else preset.labels[groupIndex]
            CustomLevel(
                id = id,
                name = labelName(label),
                startPercent = distinctStarts[groupLastIndex],
            )
        }.toPersistentList()
    }

    /**
     * The real number of levels and not the preset's: a scale with fewer grades gives fewer levels, and only sets that are
     * cut alike may share ids. Otherwise the texts of the lower levels would be dropped, as if their level was removed by
     * hand. Four levels keep the plain ids of every rubric that is stored with them.
     */
    private fun presetLevelId(number: Int, levelCount: Int): String =
        if (levelCount == LevelPreset.FOUR.count) "L$number" else "L$number-$levelCount"
}
