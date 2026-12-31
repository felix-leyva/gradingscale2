package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.GradeScale

/** Which percentage a grade stands for when it is chosen by name; null if the scale has no such grade. */
fun interface ChosenGradeStrategy {
    fun percentageOrNull(gradeScale: GradeScale, gradeName: String): Double?
}
