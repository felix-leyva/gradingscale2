package de.felixlf.gradingscale2.uicomponents.coachmark

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_inputs
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_quick_adjust
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_total_points
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_classes_all_students
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_classes_new
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_evaluations_parts
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_evaluations_start
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_grade_scales_navigation
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_grade_scales_selector
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_grade_scales_total_points
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_import_country
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_import_list
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_rubrics_new
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_weighted_add
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_weighted_result
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_weighted_scale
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

private val weightedCalculatorMarks = persistentListOf(
    CoachMark(CoachMarkTarget.WeightedGradeScale, Res.string.coach_mark_weighted_scale),
    CoachMark(CoachMarkTarget.WeightedAddGrade, Res.string.coach_mark_weighted_add),
    CoachMark(CoachMarkTarget.WeightedResult, Res.string.coach_mark_weighted_result),
)

private val evaluationsMarks = persistentListOf(
    CoachMark(CoachMarkTarget.RubricParts, Res.string.coach_mark_evaluations_parts),
    CoachMark(CoachMarkTarget.NewEvaluation, Res.string.coach_mark_evaluations_start),
)

private val rubricsMarks = persistentListOf(
    CoachMark(CoachMarkTarget.NewRubric, Res.string.coach_mark_rubrics_new),
)

private val classesMarks = persistentListOf(
    CoachMark(CoachMarkTarget.NewClass, Res.string.coach_mark_classes_new),
    CoachMark(CoachMarkTarget.AllStudents, Res.string.coach_mark_classes_all_students),
)

private val importMarks = persistentListOf(
    CoachMark(CoachMarkTarget.ImportCountry, Res.string.coach_mark_import_country),
    CoachMark(CoachMarkTarget.ImportList, Res.string.coach_mark_import_list),
)

/** The marks of [screen] in the order in which they show. All texts are together here, to be read as a whole. */
fun coachMarksOf(screen: CoachMarkScreen): ImmutableList<CoachMark> = when (screen) {
    CoachMarkScreen.GradeScaleList -> gradeScaleListMarks
    CoachMarkScreen.GradeScaleCalculator -> gradeScaleCalculatorMarks
    CoachMarkScreen.WeightedGradeCalculator -> weightedCalculatorMarks
    CoachMarkScreen.Evaluations -> evaluationsMarks
    CoachMarkScreen.Rubrics -> rubricsMarks
    CoachMarkScreen.Classes -> classesMarks
    CoachMarkScreen.Import -> importMarks
}
