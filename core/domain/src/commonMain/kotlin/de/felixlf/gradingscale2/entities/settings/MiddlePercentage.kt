package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.Levels

/**
 * The value that a rubric level of the grade counts, so that calculators and rubrics agree. Levels have whole percents, and in
 * a grade narrower than one their midpoint can reach the next grade: then the exact middle counts.
 */
internal object MiddlePercentage : ChosenGradeStrategy {
    override fun percentageOrNull(gradeScale: GradeScale, gradeName: String): Double? {
        val chosen = ChosenGrade.of(gradeScale, gradeName) ?: return null
        val levelMiddle = Levels.forGradeScale(gradeScale)[chosen.index].midpoint
        val exactMiddle = (chosen.threshold + (chosen.nextThreshold ?: 1.0)) / 2
        return chosen.firstOwn(sequenceOf(levelMiddle, exactMiddle))
    }
}
