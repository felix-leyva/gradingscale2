package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute

/**
 * The one rule which part a screen belongs to, so Back and the lit part never depend on where it was opened. Null for
 * the main tabs and for the parts themselves, which are never above another screen.
 */
internal fun partOf(route: NavKey): RubricPart? = when (route) {
    is EvaluationRoute, is GradeStudentRoute -> RubricPart.Evaluations
    CreateRubricRoute, is EditRubricRoute -> RubricPart.Rubrics
    is ClassRoute, AllStudentsRoute -> RubricPart.Classes
    else -> null
}
