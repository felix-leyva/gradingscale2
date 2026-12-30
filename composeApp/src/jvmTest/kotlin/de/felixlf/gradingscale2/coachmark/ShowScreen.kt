package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.RubricPart

/** Without `else`: a new kind of marks does not compile until it is said here where they show. */
internal fun PathSteps.showScreen(screen: CoachMarkScreen) = go {
    if (screen.isOfAPart) selectTab(Destinations.RubricsAndClasses)
    when (screen) {
        CoachMarkScreen.GradeScaleList -> selectTab(Destinations.GradeScaleList)
        CoachMarkScreen.GradeScaleCalculator -> selectTab(Destinations.GradeScaleCalculator)
        CoachMarkScreen.WeightedGradeCalculator -> selectTab(Destinations.WeightedGradeCalculator)
        CoachMarkScreen.Evaluations -> selectPart(RubricPart.Evaluations)
        CoachMarkScreen.Rubrics -> selectPart(RubricPart.Rubrics)
        CoachMarkScreen.Classes -> selectPart(RubricPart.Classes)
        CoachMarkScreen.Import -> selectTab(Destinations.GradeImporter)
    }
}

/** The screens of "Rubrics & Classes", which need [CoachMarkPartsWorld]. */
internal val CoachMarkScreen.isOfAPart: Boolean get() = RubricPart.entries.any { coachMarkScreenOf(it) == this }
