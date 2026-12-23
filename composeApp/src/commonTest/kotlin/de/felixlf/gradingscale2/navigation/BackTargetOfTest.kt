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

/** Every way to the three screens that can be opened from more than one place, as the app is today. */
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
    fun student_namesEvaluationOrList() {
        assertEquals(BackTarget.Evaluation, targetOfTop(rubricPath + evaluation + student))
        assertEquals(BackTarget.Evaluations, targetOfTop(rubricPath + student))
    }

    @Test
    fun class_namesClassesOrEvaluation() {
        assertEquals(BackTarget.Classes, targetOfTop(classesPath + ClassRoute("c")))
        assertEquals(BackTarget.Evaluation, targetOfTop(rubricPath + evaluation + ClassRoute("c")))
    }

    @Test
    fun sameClassTwice_theUpperOneCounts() =
        assertEquals(BackTarget.Evaluation, targetOfTop(classesPath + ClassRoute("c") + evaluation + ClassRoute("c")))

    @Test
    fun otherScreensAndGoneRoutes_haveNoTarget() {
        assertNull(targetOfTop(rubricPath))
        assertNull(backTargetOf(Destinations.GradeScaleList, listOf(Destinations.GradeScaleList)))
        assertNull(backTargetOf(evaluation, rubricPath))
        assertNull(backTargetOf(evaluation, emptyList()))
    }
}
