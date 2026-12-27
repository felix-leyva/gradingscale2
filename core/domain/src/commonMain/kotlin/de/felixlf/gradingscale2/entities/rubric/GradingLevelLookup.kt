package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.ImmutableList

/** Which level an exact percentage belongs to, i.e. the level its CriterionGrade is stored under. */
object GradingLevelLookup {
    /** The level of a stored [grade]. A stored key whose level is gone still counts when the grade has an exact value. */
    fun levelOf(grade: CriterionGrade, levels: ImmutableList<RubricLevel>, gradeScale: GradeScale): RubricLevel? =
        levels.firstOrNull { it.key == grade.levelKey } ?: grade.exactPercent?.let { levelFor(it, levels, gradeScale) }

    /**
     * The level an exact [percentage] (0.0..1.0) is stored under (CriterionGrade.levelKey): the option the sheet
     * highlights and the badge the leaf shows. Both branches look at [RubricCalculator.gradedPercentage], the value the
     * calculator grades with, so the badge never disagrees with the grade of a single-leaf main.
     * One-per-grade levels (RubricLevel.grade != null) use the scale's own lookup: on Niedersachsen (threshold 0.625)
     * 0.627 is grade 3, although level 3 starts at the rounded 0.63. Custom levels take the first best-first level whose
     * start is reached, else the last level (unvalidated custom levels whose last start is above 0).
     * Null only for an empty level list.
     */
    fun levelFor(percentage: Double, levels: ImmutableList<RubricLevel>, gradeScale: GradeScale): RubricLevel? {
        if (levels.isEmpty()) return null
        val match = if (levels.all { it.grade != null }) {
            gradeLevel(percentage, levels, gradeScale)
        } else {
            customLevel(RubricCalculator.gradedPercentage(percentage), levels)
        }
        return match ?: levels.last()
    }

    private fun gradeLevel(percentage: Double, levels: ImmutableList<RubricLevel>, gradeScale: GradeScale): RubricLevel? {
        val gradeKey = gradeScale.gradeByPercentageOrNull(percentage)?.uuid
        return levels.firstOrNull { it.key == gradeKey }
    }

    private fun customLevel(graded: Double, levels: ImmutableList<RubricLevel>): RubricLevel? =
        levels.firstOrNull { it.startPercent <= graded }
}
