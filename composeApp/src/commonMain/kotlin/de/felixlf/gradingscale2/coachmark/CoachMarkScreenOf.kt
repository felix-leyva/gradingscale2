package de.felixlf.gradingscale2.coachmark

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.navigation.Destinations

/** The marks that belong to the screen on top; null for a screen without marks. */
internal fun coachMarkScreenOf(route: NavKey): CoachMarkScreen? = when (route) {
    Destinations.GradeScaleList -> CoachMarkScreen.GradeScaleList
    Destinations.GradeScaleCalculator -> CoachMarkScreen.GradeScaleCalculator
    else -> null
}
