package de.felixlf.gradingscale2.coachmark

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart

/** The marks that belong to the screen on top; null for a screen without marks. */
internal fun coachMarkScreenOf(route: NavKey): CoachMarkScreen? = when (route) {
    Destinations.GradeScaleList -> CoachMarkScreen.GradeScaleList
    Destinations.GradeScaleCalculator -> CoachMarkScreen.GradeScaleCalculator
    Destinations.WeightedGradeCalculator -> CoachMarkScreen.WeightedGradeCalculator
    RubricPart.Evaluations -> CoachMarkScreen.Evaluations
    RubricPart.Rubrics -> CoachMarkScreen.Rubrics
    RubricPart.Classes -> CoachMarkScreen.Classes
    Destinations.GradeImporter -> CoachMarkScreen.Import
    else -> null
}
