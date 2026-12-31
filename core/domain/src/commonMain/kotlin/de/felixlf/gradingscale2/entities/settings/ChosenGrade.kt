package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale

/** A grade that was chosen by name, at its [index] in the best-first grades of [scale]. */
internal class ChosenGrade private constructor(val scale: GradeScale, val index: Int) {
    private val grade: Grade = scale.sortedGrades[index]
    val threshold: Double = grade.percentage

    /** The threshold of the grade directly above, null for the best one. */
    val nextThreshold: Double? = scale.sortedGrades.getOrNull(index - 1)?.percentage

    /**
     * The first of [candidates] that the app reads as this grade. Asking the real lookup keeps its rule in one place. A grade
     * whose twin has the same threshold may have no such percentage and gets that threshold.
     */
    fun firstOwn(candidates: Sequence<Double>): Double =
        candidates.firstOrNull { scale.gradeByPercentageOrNull(it)?.uuid == grade.uuid } ?: threshold

    companion object {
        /** Of two grades with one name the better one, as in [GradeScale.getPercentageOrNull]. */
        fun of(gradeScale: GradeScale, gradeName: String): ChosenGrade? = gradeScale.sortedGrades
            .indexOfFirst { it.namedGrade == gradeName }
            .takeIf { it >= 0 }
            ?.let { ChosenGrade(gradeScale, it) }
    }
}
