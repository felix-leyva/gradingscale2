package de.felixlf.gradingscale2.navigation

import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlin.test.Test
import kotlin.test.assertEquals

class EditingRoutesTest {
    @Test
    fun onlyRubricNewRubricAndClass_areEditing() {
        val expected = mapOf(
            CreateRubricRoute to true,
            EditRubricRoute("r1") to true,
            EvaluationRoute("e1") to false,
            GradeStudentRoute("e1", "s1") to false,
            ClassRoute("c1") to true,
            AllStudentsRoute to false,
        )
        assertEquals(expected, allRoutes.associateWith(::isEditing))
    }

    @Test
    fun tabsAndLists_areNeutral() =
        (Destinations.entries + RubricPart.entries).forEach { assertEquals(false, isEditing(it), it.toString()) }
}
