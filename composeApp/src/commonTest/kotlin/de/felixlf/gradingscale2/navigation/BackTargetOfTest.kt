package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.uicomponents.adaptive.BackTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Every way to the evaluation; student and class have one fixed parent. */
class BackTargetOfTest {
    private val rubricPath = listOf(Destinations.GradeScaleList, Destinations.Rubrics, EditRubricRoute("r"), EvaluationListRoute("r"))
    private val classesPath = listOf<NavKey>(Destinations.GradeScaleList, Destinations.Classes)
    private val evaluation = EvaluationRoute("e")
    private val student = GradeStudentRoute("e", "s")

    private fun targetOfTop(stack: List<NavKey>) = backTargetOf(stack.last(), stack)

    @Test
    fun evaluation_namesListClassOrClasses() {
        assertEquals(BackTarget.Evaluations, targetOfTop(rubricPath + evaluation))
        assertEquals(BackTarget.Classes, targetOfTop(classesPath + evaluation))
        assertEquals(BackTarget.Class, targetOfTop(classesPath + ClassRoute("c") + evaluation))
    }

    @Test
    fun evaluationUnderTheStudent_keepsItsOwnTarget() {
        assertEquals(BackTarget.Evaluations, backTargetOf(evaluation, rubricPath + evaluation + student))
        assertEquals(BackTarget.Class, backTargetOf(evaluation, classesPath + ClassRoute("c") + evaluation + student))
    }

    /** A saved state of an older version can still hold this. */
    @Test
    fun sameEvaluationTwice_theUpperOneCounts() =
        assertEquals(BackTarget.Class, targetOfTop(classesPath + evaluation + ClassRoute("c") + evaluation))

    @Test
    fun otherScreensAndGoneRoutes_haveNoTarget() {
        assertNull(targetOfTop(rubricPath))
        assertNull(targetOfTop(rubricPath + evaluation + student))
        assertNull(backTargetOf(Destinations.GradeScaleList, listOf(Destinations.GradeScaleList)))
        assertNull(backTargetOf(evaluation, rubricPath))
        assertNull(backTargetOf(evaluation, emptyList()))
    }
}
