package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.PointedGrade
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Pure calculation rules for rubric leaf values, main-criterion subtotals, and final grades (spec §6).
 */
object RubricCalculator {
    /**
     * Compensates for IEEE-754 underflow (e.g. 0.4799999999999999 instead of 0.48) when comparing computed values
     * against exact thresholds. Public so a shown result uses the same value as its grade (see [gradedPercentage]).
     */
    const val THRESHOLD_EPSILON: Double = 1e-9

    /**
     * The value a threshold is compared with: [percentage] plus [THRESHOLD_EPSILON], at most `1.0`. A result text
     * derived from this (not from the raw fraction) never shows less than the threshold its grade reached, e.g.
     * `0.25 × 0.27 + 0.75 × 0.99 = 0.8099999999999999` is graded, and should read, as 81 %.
     */
    fun gradedPercentage(percentage: Double): Double = (percentage + THRESHOLD_EPSILON).coerceAtMost(1.0)

    /**
     * Share of the final grade carried by a sub-criterion (`main × sub`, both `0.0..1.0`). Weights are fractions, so
     * leaf effective weights sum to `1.0` across the rubric without any percent rescaling.
     */
    fun effectiveWeight(mainWeight: Double, subWeight: Double): Double {
        // Range checks alone also reject NaN and ±∞.
        require(mainWeight in 0.0..1.0) { "mainWeight must be in 0.0..1.0, was $mainWeight" }
        require(subWeight in 0.0..1.0) { "subWeight must be in 0.0..1.0, was $subWeight" }
        return mainWeight * subWeight
    }

    /**
     * Value of a graded leaf criterion as a `0.0..1.0` fraction, null if the grade does not count. Null for a damaged
     * grade: falling back to the midpoint would invent a grade the teacher never gave.
     */
    fun leafValue(
        grade: CriterionGrade,
        levels: ImmutableList<RubricLevel>,
    ): Double? = if (grade.isDamaged) {
        null
    } else {
        countedValue(grade, levels.firstOrNull { it.key == grade.levelKey })
    }

    /**
     * What a readable grade counts when [level] is what the rubric still has for its key, null if it has none. An exact
     * percentage is what the teacher typed, so it counts also then: only the label it was filed under is gone (#122, Q1).
     * This is the one place of that rule.
     */
    private fun countedValue(grade: CriterionGrade, level: RubricLevel?): Double? = grade.exactPercent ?: level?.midpoint

    /**
     * Computes leaf values, main-criterion subtotals, and the provisional/final result for a single
     * student's [grades].
     */
    fun calculate(
        rubric: Rubric,
        gradeScale: GradeScale,
        grades: ImmutableList<CriterionGrade>,
    ): RubricResult {
        if (grades.isNotEmpty()) {
            val first = grades.first()
            require(grades.all { it.evaluationId == first.evaluationId && it.studentId == first.studentId }) {
                "All CriterionGrade entries must belong to a single evaluation and student"
            }
            require(grades.map { it.criterionId }.toSet().size == grades.size) {
                "Duplicate CriterionGrade entries for the same criterionId are not allowed"
            }
        }

        val levels = Levels.forRubric(rubric, gradeScale)
        val levelsByKey = levels.distinctBy { it.key }.associateBy { it.key }
        val gradesByCriterionId = grades.associateBy { it.criterionId }

        val mainResults = rubric.criteria.map { main ->
            calculateMainCriterion(main, gradeScale, levelsByKey, gradesByCriterionId)
        }.toImmutableList()

        val allLeaves = mainResults.flatMap { it.leaves }
        val gradedLeaves = allLeaves.filter { it.isGraded }
        val gradedWeightSum = gradedLeaves.sumOf { it.effectiveWeight }

        // Guard against 0.0 / 0.0 when only zero-weight criteria have been graded.
        val finalPercentage = if (gradedWeightSum > 0.0) {
            val weightedSum = gradedLeaves.sumOf { it.effectiveWeight * it.value!! }
            (weightedSum / gradedWeightSum).coerceIn(0.0, 1.0)
        } else {
            null
        }
        val finalGrade = finalPercentage?.let { resolveGrade(gradeScale, it) }

        return RubricResult(
            mainCriteria = mainResults,
            gradedLeafCount = gradedLeaves.size,
            totalLeafCount = allLeaves.size,
            finalPercentage = finalPercentage,
            finalGrade = finalGrade,
        )
    }

    private fun calculateMainCriterion(
        main: Criterion,
        gradeScale: GradeScale,
        levelsByKey: Map<String, RubricLevel>,
        gradesByCriterionId: Map<String, CriterionGrade>,
    ): MainCriterionResult {
        if (main.isLeaf) {
            val leaf = leafResult(main.id, main.weight, gradesByCriterionId[main.id], levelsByKey)
            val value = leaf.value
            return MainCriterionResult(
                criterionId = main.id,
                weight = main.weight,
                gradedCount = if (value != null) 1 else 0,
                totalCount = 1,
                subtotalPercentage = value,
                subtotalGrade = value?.let { resolveGrade(gradeScale, it) },
                weightedContribution = value?.let { it * main.weight },
                leaves = persistentListOf(leaf),
            )
        }

        val leaves = main.subCriteria.map { sub ->
            leafResult(sub.id, effectiveWeight(main.weight, sub.weight), gradesByCriterionId[sub.id], levelsByKey)
        }.toImmutableList()

        val totalCount = main.subCriteria.size
        val gradedCount = leaves.count { it.isGraded }
        val subtotalPercentage = if (gradedCount == totalCount) {
            val weighted = main.subCriteria.indices.sumOf { index ->
                main.subCriteria[index].weight * leaves[index].value!!
            }
            weighted.coerceIn(0.0, 1.0)
        } else {
            null
        }

        return MainCriterionResult(
            criterionId = main.id,
            weight = main.weight,
            gradedCount = gradedCount,
            totalCount = totalCount,
            subtotalPercentage = subtotalPercentage,
            subtotalGrade = subtotalPercentage?.let { resolveGrade(gradeScale, it) },
            weightedContribution = subtotalPercentage?.let { it * main.weight },
            leaves = leaves,
        )
    }

    private fun leafResult(
        criterionId: String,
        effectiveWeight: Double,
        grade: CriterionGrade?,
        levelsByKey: Map<String, RubricLevel>,
    ): LeafCriterionResult {
        val readable = grade?.takeUnless { it.isDamaged }
        val value = readable?.let { countedValue(it, levelsByKey[it.levelKey]) }
        return LeafCriterionResult(
            criterionId = criterionId,
            effectiveWeight = effectiveWeight,
            value = value,
            isExact = readable?.exactPercent != null,
            isDamaged = grade?.isDamaged == true,
            isLevelGone = readable != null && value == null,
        )
    }

    private fun resolveGrade(
        gradeScale: GradeScale,
        percentage: Double,
    ): PointedGrade? = gradeScale.gradeByPercentageOrNull(percentage)
}
