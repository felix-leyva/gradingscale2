package de.felixlf.gradingscale2.uicomponents.coachmark

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_inputs
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_quick_adjust
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_total_points
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_grade_scales_navigation
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_grade_scales_selector
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_grade_scales_total_points
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val gradeScaleListMarks = persistentListOf(
    CoachMark(CoachMarkTarget.GradeScaleSelector, Res.string.coach_mark_grade_scales_selector),
    CoachMark(CoachMarkTarget.GradeScaleTotalPoints, Res.string.coach_mark_grade_scales_total_points),
    CoachMark(CoachMarkTarget.MainNavigation, Res.string.coach_mark_grade_scales_navigation),
)

private val gradeScaleCalculatorMarks = persistentListOf(
    CoachMark(CoachMarkTarget.CalculatorTotalPoints, Res.string.coach_mark_calculator_total_points),
    CoachMark(CoachMarkTarget.CalculatorInputs, Res.string.coach_mark_calculator_inputs),
    CoachMark(CoachMarkTarget.CalculatorQuickAdjust, Res.string.coach_mark_calculator_quick_adjust),
)

/** The marks of [screen] in the order in which they show. All texts are together here, to be read as a whole. */
fun coachMarksOf(screen: CoachMarkScreen): ImmutableList<CoachMark> = when (screen) {
    CoachMarkScreen.GradeScaleList -> gradeScaleListMarks
    CoachMarkScreen.GradeScaleCalculator -> gradeScaleCalculatorMarks
}
