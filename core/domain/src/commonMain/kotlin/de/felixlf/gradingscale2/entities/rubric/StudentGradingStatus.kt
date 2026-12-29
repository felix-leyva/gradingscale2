package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.PointedGrade

/**
 * What a student picker shows for one student (boards 03 / 06). Derived from RubricResult so pickers, lists and the
 * grading screens (#22/#23) never re-implement the rule. Labels stay out of the domain: the UI maps the variants.
 */
sealed interface StudentGradingStatus {
    /** No leaf graded yet ("Not started"); also a rubric without leaves, which cannot be graded. */
    data object NotStarted : StudentGradingStatus

    /**
     * Some leaves graded ("3 of 6 graded"); no grade is shown because the result is provisional. [gradedCount] is 0 when
     * the only stored grades have a level that is gone: the teacher did grade this student.
     */
    data class InProgress(val gradedCount: Int, val totalCount: Int) : StudentGradingStatus

    /**
     * At least one stored grade cannot be read. It goes before every other variant, so that such a student never reads
     * as "Not started" or done.
     */
    data class Unreadable(val unreadableCount: Int, val gradedCount: Int, val totalCount: Int) : StudentGradingStatus

    /** Every leaf graded: final [percentage] (0.0..1.0) and its grade; [grade] null when the scale has no band for it. */
    data class Complete(val percentage: Double, val grade: PointedGrade?) : StudentGradingStatus

    companion object {
        /**
         * Any damaged grade → Unreadable; isFinal with a percentage → Complete; any graded leaf or level that is gone →
         * InProgress (also the theoretical isFinal-without-percentage case, so a final grade is never shown without a
         * number); else NotStarted.
         */
        fun of(result: RubricResult): StudentGradingStatus {
            val percentage = result.finalPercentage
            return when {
                result.damagedCount > 0 -> Unreadable(result.damagedCount, result.gradedLeafCount, result.totalLeafCount)
                result.isFinal && percentage != null -> Complete(percentage, result.finalGrade)
                result.gradedLeafCount > 0 || result.levelGoneCount > 0 -> InProgress(result.gradedLeafCount, result.totalLeafCount)
                else -> NotStarted
            }
        }
    }
}
