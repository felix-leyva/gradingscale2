package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlin.test.Test
import kotlin.test.assertEquals

/** The callbacks each screen gets from navEntryProvider: they change the route of that screen, wherever the user is. */
@OptIn(ExperimentalTestApi::class)
class LateEventsTest {
    private val probes = ProbeScreens()
    private val app = NavTestApp(listOf(probes.module))
    private val evaluation = EvaluationRoute("e1")
    private val student = GradeStudentRoute("e1", "s1")

    private fun part(route: NavKey) = checkNotNull(partOf(route))

    private fun stackOf(part: RubricPart): List<NavKey> = app.controller.state.stackOf(part)

    @Test
    fun `Each screen closes its own route also when its part or the tab is hidden`() = app.run {
        val closeable = listOf(
            CreateRubricRoute to "onClose",
            EditRubricRoute("r1") to "onBack",
            evaluation to "onBack",
            student to "onBack",
            ClassRoute("c1") to "onBack",
            AllStudentsRoute to "onBack",
        )
        assertEquals(allRoutes.toSet(), closeable.map { it.first }.toSet())
        closeable.forEach { (route, callbackName) ->
            val owner = part(route)
            listOf<AppNavController.() -> Unit>(
                { selectTab(Destinations.GradeScaleCalculator) },
                { selectPart(RubricPart.entries.first { it != owner }) },
            ).forEach { hide ->
                go { selectTab(Destinations.RubricsAndClasses) }
                go { if (route is GradeStudentRoute) openGrading(route.evaluationId, route.studentId) else open(route) }
                val lateAnswer = probes.callback(callbackName)
                go(hide)
                val hidden = app.controller.state
                val expected = hidden.stackOf(owner) - route

                repeat(2) {
                    runOnIdle { lateAnswer("") }
                    assertEquals(expected, stackOf(owner), "$route")
                }

                assertEquals(hidden.tab to hidden.part, app.controller.state.run { tab to part })
                go { close(evaluation) }
            }
        }
    }

    /**
     * The answer that leads to another screen ("evaluation created") arrives in the frame of the tap on another part or tab,
     * before the screen is gone.
     */
    @Test
    fun `No late answer pulls the user out of another part or tab`() = app.run {
        val leading = listOf(
            RubricPart.Evaluations to listOf("onOpenEvaluation", "onStartGrading", "onNewRubric"),
            RubricPart.Rubrics to listOf("onNewRubric", "onOpenRubric"),
            RubricPart.Classes to listOf("onOpenClass", "onOpenAllStudents", "onOpenEvaluation"),
            evaluation to listOf("onStartGrading"),
            EditRubricRoute("r1") to listOf("onStartGrading", "onStartGradingWithoutStudents"),
            ClassRoute("c1") to listOf("onOpenEvaluation"),
        )
        leading.forEach { (screen, callbackNames) ->
            val owner = screen as? RubricPart ?: part(screen)
            callbackNames.forEach { callbackName ->
                listOf<AppNavController.() -> Unit>(
                    { selectTab(Destinations.GradeScaleCalculator) },
                    { selectPart(RubricPart.entries.first { it != owner }) },
                ).forEach { hide ->
                    go { selectTab(Destinations.RubricsAndClasses) }
                    go { if (screen is RubricPart) selectPart(screen) else open(screen) }
                    val lateAnswer = probes.callback(callbackName)

                    runOnIdle {
                        app.controller.hide()
                        val elsewhere = app.controller.state
                        lateAnswer("late")
                        assertEquals(elsewhere, app.controller.state, "$callbackName of $screen")
                    }
                    waitForIdle()
                    go { close(screen) }
                }
            }
        }
    }

    /** "Evaluation deleted" while its student is open: the arrow of the student would name something that is gone. */
    @Test
    fun `A deleted evaluation takes its student with it`() = app.run {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(evaluation) }
        val deleted = probes.callback("onBack")
        tap("onStartGrading", "s1")

        runOnIdle { deleted("") }
        waitForIdle()

        assertEquals(ProbeScreens.EVALUATIONS, probes.shown.name)
    }

    @Test
    fun `A saved wizard, a duplicate and a copied class take the place of their own route`() = app.run {
        listOf(
            Triple(CreateRubricRoute, "onRubricSaved", EditRubricRoute("new")),
            Triple(EditRubricRoute("r1"), "onOpenRubric", EditRubricRoute("new")),
            Triple(ClassRoute("c1"), "onOpenClass", ClassRoute("new")),
        ).forEach { (route, callbackName, newRoute) ->
            go { selectTab(Destinations.RubricsAndClasses) }
            go { open(route) }
            val lateAnswer = probes.callback(callbackName)
            go { selectTab(Destinations.GradeScaleList) }

            runOnIdle { lateAnswer("new") }

            assertEquals(Destinations.GradeScaleList, app.controller.state.tab)
            assertEquals(listOf<NavKey>(newRoute), stackOf(part(route)))
            go { close(newRoute) }
        }
    }

    @Test
    fun `Every link to a student has the evaluation below it`() = app.run {
        go { selectTab(Destinations.RubricsAndClasses) }
        tap("onStartGrading", "s1")
        assertEquals(listOf(evaluation, student), stackOf(RubricPart.Evaluations))
        tap("onBack")
        assertEquals("Evaluation e1", probes.shown.name)
        tap("onBack")
        tap("onOpenEvaluation", "e1")
        tap("onStartGrading", "s2")
        assertEquals(listOf(evaluation, GradeStudentRoute("e1", "s2")), stackOf(RubricPart.Evaluations))
        go { selectPart(RubricPart.Rubrics) }
        go { open(EditRubricRoute("r1")) }

        tap("onStartGrading", "s1")

        assertEquals(listOf(evaluation, student), stackOf(RubricPart.Evaluations))
        assertEquals(listOf<NavKey>(EditRubricRoute("r1")), stackOf(RubricPart.Rubrics))
        assertEquals("Student s1", probes.shown.name)
    }

    /** Nobody to grade: the evaluation says so and has "Edit class". */
    @Test
    fun `A new evaluation of an empty class opens itself`() = app.run {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(EditRubricRoute("r1")) }

        tap("onStartGradingWithoutStudents", "e2")

        assertEquals("Evaluation e2", probes.shown.name)
        assertEquals(listOf<NavKey>(EditRubricRoute("r1")), stackOf(RubricPart.Rubrics))
    }

    /** The wide list of classes shows the class itself; the phone opens it. */
    @Test
    fun `The evaluation of a class opens in Evaluations and the class stays`() = app.run {
        go {
            selectTab(Destinations.RubricsAndClasses)
            selectPart(RubricPart.Classes)
        }
        tap("onOpenAllStudents")
        tap("onBack")
        tap("onOpenEvaluation", "e1")
        assertEquals("Evaluation e1", probes.shown.name)
        go { selectPart(RubricPart.Classes) }
        tap("onOpenClass", "c1")
        tap("onOpenEvaluation", "e2")

        assertEquals(listOf<NavKey>(EvaluationRoute("e2")), stackOf(RubricPart.Evaluations))
        tap("onBack")
        assertEquals(ProbeScreens.EVALUATIONS, probes.shown.name)
        go { selectPart(RubricPart.Classes) }
        assertEquals("Class c1", probes.shown.name)
    }

    @Test
    fun `New rubric of the empty list opens the wizard, or what is open in Rubrics`() = app.run {
        go { selectTab(Destinations.RubricsAndClasses) }
        assertEquals(ProbeScreens.EVALUATIONS, probes.shown.name)
        tap("onNewRubric")
        assertEquals(ProbeScreens.WIZARD, probes.shown.name)
        tap("onClose")
        assertEquals(ProbeScreens.RUBRICS, probes.shown.name)

        go { open(EditRubricRoute("draft")) }
        go { selectPart(RubricPart.Evaluations) }
        assertEquals(ProbeScreens.EVALUATIONS_WITH_OPEN_RUBRIC, probes.shown.name)
        tap("onNewRubric")

        assertEquals("${ProbeScreens.EDITOR} draft", probes.shown.name)
        assertEquals(listOf<NavKey>(EditRubricRoute("draft")), stackOf(RubricPart.Rubrics))
    }

    private fun ComposeUiTest.go(change: AppNavController.() -> Unit) = with(app) { navigate(change) }

    private fun ComposeUiTest.tap(callbackName: String, argument: String = "") {
        runOnIdle { probes.call(callbackName, argument) }
        waitForIdle()
    }
}
