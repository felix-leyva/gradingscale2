package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.GradeScale

/** The threshold of the grade, as the app always did. */
internal object LowestPercentage : ChosenGradeStrategy {
    override fun percentageOrNull(gradeScale: GradeScale, gradeName: String): Double? = gradeScale.getPercentageOrNull(gradeName)
}
