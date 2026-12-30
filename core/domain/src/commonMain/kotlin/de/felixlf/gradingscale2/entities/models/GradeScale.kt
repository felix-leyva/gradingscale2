package de.felixlf.gradingscale2.entities.models

import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.ceil

/** Steps of the two percent decimals the app shows in a `0.0..1.0` fraction. */
private const val SHOWN_STEPS = 10_000

/** Far below one step, far above the noise of a threshold times [SHOWN_STEPS]: `0.29 * 10_000` is just under 2900. */
private const val STEP_NOISE = 1e-5

/**
 * Represents a grade scale with a list of grades.
 * @property id The unique identifier of the grade scale.
 * @property gradeScaleName The name of the grade scale.
 * @property totalPoints The total points of the grade scale. Must be greater than 0.
 * @param grades The list of [Grade] in the grade scale.
 * @property sortedPointedGrades The list of [PointedGrade] sorted by percentage.
 */
@Serializable
data class GradeScale(
    val id: String,
    val gradeScaleName: String,
    val totalPoints: Double,
    @Serializable(with = PersistentListSerializer::class)
    val grades: PersistentList<Grade>,
) {
    init {
        require(totalPoints.isFinite() && totalPoints > 0.0) { "Total points must be finite and greater than 0" }
    }

    @Transient
    val sortedGrades = grades.sortedByDescending { it.percentage }.toImmutableList()

    @Transient
    val sortedPointedGrades: ImmutableList<PointedGrade> =
        sortedGrades.map { it.toPointedGrade(totalPoints) }.toImmutableList()

    @Transient
    val gradesNamesList = sortedGrades.map { it.namedGrade }.toImmutableList()

    fun getPercentageOrNull(gradeName: String): Double? =
        sortedGrades.find { it.namedGrade == gradeName }?.percentage

    /**
     * A threshold counts as reached within [RubricCalculator.THRESHOLD_EPSILON], because percentages come from
     * divisions and averages: `8.1 / 10` is `0.8099999999999999`. The tolerance is applied here so callers pass the
     * raw value and none of them can forget it.
     */
    fun gradeByPercentageOrNull(percentage: Double): PointedGrade? {
        if (sortedGrades.isEmpty()) return null
        val graded = RubricCalculator.gradedPercentage(validPercentage(percentage))
        return sortedGrades
            .find { graded >= it.percentage }
            ?.toPointedGrade(totalPoints)
            ?: sortedPointedGrades.lastOrNull()
    }

    fun gradeByPointsOrNull(points: Double): PointedGrade? {
        if (sortedGrades.isEmpty()) return null
        val safePoints = if (points.isFinite()) points.coerceIn(0.0, totalPoints) else 0.0
        return gradeByPercentageOrNull(safePoints / totalPoints)
    }

    fun nameByPercentageOrNull(percentage: Double): String? =
        gradeByPercentageOrNull(percentage)?.namedGrade

    fun gradeByPercentage(percentage: Double): PointedGrade =
        gradeByPercentageOrNull(percentage) ?: throw NoSuchElementException("GradeScale has no grades")

    fun gradeByPoints(points: Double): PointedGrade =
        gradeByPointsOrNull(points) ?: throw NoSuchElementException("GradeScale has no grades")

    /**
     * The band of the grade that [percentage] gets, null without grades. The last grade starts at 0, because it also
     * catches everything below its threshold.
     */
    fun percentRangeAt(percentage: Double): GradePercentRange? {
        val graded = gradeByPercentageOrNull(percentage) ?: return null
        val index = sortedGrades.indexOfFirst { it.uuid == graded.uuid }
        val start = if (index == sortedGrades.lastIndex) 0.0 else graded.percentage
        val end = sortedGrades.getOrNull(index - 1)?.let { shownPercentBelow(it.percentage) } ?: 1.0
        return GradePercentRange(gradeName = graded.namedGrade, start = start, end = end.coerceAtLeast(start))
    }

    /** The largest percentage with two decimals that does not reach [threshold]. */
    private fun shownPercentBelow(threshold: Double): Double = (ceil(threshold * SHOWN_STEPS - STEP_NOISE) - 1) / SHOWN_STEPS

    private fun validPercentage(percentage: Double): Double =
        if (percentage.isFinite()) percentage.coerceIn(0.0, 1.0) else 0.0

    fun nameByPercentage(percentage: Double): String =
        nameByPercentageOrNull(percentage) ?: ""
}
