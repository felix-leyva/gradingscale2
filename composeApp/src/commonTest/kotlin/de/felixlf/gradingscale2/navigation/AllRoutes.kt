package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute

/** One of each route above a tab. AppNavStateCodecTest fails when a registered route is missing here. */
internal val allRoutes: List<NavKey> = listOf(
    CreateRubricRoute,
    EditRubricRoute("r1"),
    EvaluationListRoute("r1"),
    EvaluationRoute("e1"),
    GradeStudentRoute("e1", "s1"),
    ClassRoute("c1"),
    AllStudentsRoute,
)
