package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlin.test.Test
import kotlin.test.assertEquals

/** The callbacks each screen gets from navEntryProvider: they change the route of that screen, wherever the user is. */
@OptIn(ExperimentalTestApi::class)
class LateEventsTest {
    private val probes = ProbeScreens()
    private val app = NavTestApp(listOf(probes.module))

    @Test
    fun `Each screen closes its own route also when another one covers it or the tab is left`() = app.run {
        val closeable = listOf(
            CreateRubricRoute to "onClose",
            EditRubricRoute("r1") to "onBack",
            EvaluationListRoute("r1") to "onBack",
            EvaluationRoute("e1") to "onBack",
            GradeStudentRoute("e1", "s1") to "onBack",
            ClassRoute("c1") to "onBack",
            AllStudentsRoute to "onBack",
        )
        assertEquals(allRoutes.toSet(), closeable.map { it.first }.toSet())
        val cover = ClassRoute("cover")
        closeable.forEach { (route, callbackName) ->
            go { selectTab(Destinations.Classes) }
            go { open(route) }
            val lateAnswer = probes.callback(callbackName)
            go { open(cover) }
            go { selectTab(Destinations.GradeScaleCalculator) }

            runOnIdle { lateAnswer("") }

            assertEquals(Destinations.GradeScaleCalculator, app.controller.state.tab)
            assertEquals(listOf<NavKey>(cover), app.controller.state.classes)
            runOnIdle { lateAnswer("") }
            assertEquals(listOf<NavKey>(cover), app.controller.state.classes)
            go { close(cover) }
        }
    }

    @Test
    fun `A saved wizard, a duplicate and a copied class take the place of their own route`() = app.run {
        listOf(
            Triple(CreateRubricRoute, "onRubricSaved", EditRubricRoute("new")),
            Triple(EditRubricRoute("r1"), "onOpenRubric", EditRubricRoute("new")),
            Triple(ClassRoute("c1"), "onOpenClass", ClassRoute("new")),
        ).forEach { (route, callbackName, newRoute) ->
            go { selectTab(Destinations.Rubrics) }
            go { open(route) }
            val lateAnswer = probes.callback(callbackName)
            go { selectTab(Destinations.GradeScaleList) }

            runOnIdle { lateAnswer("new") }

            assertEquals(Destinations.GradeScaleList, app.controller.state.tab)
            assertEquals(listOf<NavKey>(newRoute), app.controller.state.rubrics)
            go { close(newRoute) }
        }
    }

    @Test
    fun `Every link to a student has the evaluation below it`() = app.run {
        go { selectTab(Destinations.Rubrics) }
        go { open(EditRubricRoute("r1")) }
        tap("onUseForEvaluation", "r1")
        val list = listOf(EditRubricRoute("r1"), EvaluationListRoute("r1"))
        tap("onStartGrading", "s1")
        assertEquals(list + EvaluationRoute("e1") + GradeStudentRoute("e1", "s1"), app.controller.state.rubrics)
        tap("onBack")
        assertEquals("Evaluation e1", probes.shown.name)
        tap("onBack")
        tap("onOpenEvaluation", "e1")
        tap("onStartGrading", "s2")
        assertEquals(list + EvaluationRoute("e1") + GradeStudentRoute("e1", "s2"), app.controller.state.rubrics)
        tap("onBack")
        assertEquals(list + EvaluationRoute("e1"), app.controller.state.rubrics)

        go { selectTab(Destinations.Classes) }
        tap("onOpenAllStudents")
        tap("onBack")
        tap("onOpenEvaluation", "e1")
        tap("onBack")
        tap("onOpenClass", "c1")
        tap("onOpenEvaluation", "e2")
        assertEquals(listOf(ClassRoute("c1"), EvaluationRoute("e2")), app.controller.state.classes)
    }

    private fun ComposeUiTest.go(change: AppNavController.() -> Unit) = with(app) { navigate(change) }

    private fun ComposeUiTest.tap(callbackName: String, argument: String = "") {
        runOnIdle { probes.call(callbackName, argument) }
        waitForIdle()
    }
}
