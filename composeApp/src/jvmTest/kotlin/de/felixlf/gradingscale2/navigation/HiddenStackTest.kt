package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** What happens to the screens (ViewModel, SavedStateHandle, rememberSaveable) when their tab, part or route is left. */
@OptIn(ExperimentalTestApi::class)
class HiddenStackTest {
    private val probes = ProbeScreens()
    private val app = NavTestApp(listOf(probes.module))

    private val routeOfPart = mapOf<RubricPart, NavKey>(
        RubricPart.Evaluations to EvaluationRoute("e1"),
        RubricPart.Rubrics to EditRubricRoute("r1"),
        RubricPart.Classes to ClassRoute("c1"),
    )
    private val screenOfPart = mapOf(
        RubricPart.Evaluations to "Evaluation e1",
        RubricPart.Rubrics to "${ProbeScreens.EDITOR} r1",
        RubricPart.Classes to "Class c1",
    )

    @Test
    fun `A change of tab or part keeps the screens of all three parts`() = runApp {
        val kept = buildMap {
            RubricPart.entries.forEach { part ->
                navigate {
                    selectTab(Destinations.RubricsAndClasses)
                    selectPart(part)
                }
                enter("text of ${probes.shown.name}")
                put(controller.current, probes.shown)
                navigate { open(routeOfPart.getValue(part)) }
                enter("text of ${probes.shown.name}")
                put(controller.current, probes.shown)
            }
        }
        assertEquals(6, kept.size)

        Destinations.entries.forEach { navigate { selectTab(it) } }
        navigate { selectTab(Destinations.RubricsAndClasses) }

        RubricPart.entries.forEach { part ->
            navigate { selectPart(part) }
            assertKept(kept.getValue(controller.current))
        }
        RubricPart.entries.forEach { part ->
            navigate {
                selectPart(part)
                back()
            }
            assertKept(kept.getValue(part))
        }
    }

    @Test
    fun `The other tabs are dropped when they are left and Grades List always stays`() = runApp {
        val gradesList = probes.shown.viewModel
        enter("kept")
        listOf(
            Destinations.GradeScaleCalculator to ProbeScreens.CALCULATOR,
            Destinations.WeightedGradeCalculator to ProbeScreens.WEIGHTED_CALCULATOR,
            Destinations.GradeImporter to ProbeScreens.IMPORTER,
        ).forEach { (tab, name) ->
            listOf(Destinations.RubricsAndClasses, Destinations.GradeScaleList).forEach { nextTab ->
                navigate { selectTab(tab) }
                assertEquals(name, probes.shown.name)
                assertEquals("", probes.shown.savedText)
                enter("dropped")
                probes.cleared.clear()

                navigate { selectTab(nextTab) }

                assertEquals(listOf(name), probes.cleared)
            }
        }
        assertEquals(ProbeScreens.GRADES_LIST, probes.shown.name)
        assertSame(gradesList, probes.shown.viewModel)
        assertEquals("kept", probes.shown.savedText)
    }

    @Test
    fun `A route removed from a hidden part is cleared and opens empty again`() = runApp {
        val route = EditRubricRoute("r1")
        val name = screenOfPart.getValue(RubricPart.Rubrics)
        navigate {
            selectTab(Destinations.RubricsAndClasses)
            open(route)
        }
        enter("old")
        val removed = probes.shown.viewModel
        navigate { selectPart(RubricPart.Classes) }
        assertEquals(emptyList(), probes.cleared)

        navigate { close(route) }

        assertEquals(listOf(name), probes.cleared)
        assertEquals(ProbeScreens.CLASSES, probes.shown.name)
        navigate { selectPart(RubricPart.Rubrics) }
        assertEquals(ProbeScreens.RUBRICS, probes.shown.name)
        navigate { open(route) }
        assertNotSame(removed, probes.shown.viewModel)
        assertRestored(name, "")
    }

    @Test
    fun `Back clears the screen that is left and nothing else`() = runApp {
        navigate {
            selectTab(Destinations.RubricsAndClasses)
            open(ClassRoute("c1"))
        }
        navigate { back() }
        assertEquals(listOf("Class c1"), probes.cleared)
        assertEquals(ProbeScreens.CLASSES, probes.shown.name)

        navigate { back() }
        assertEquals(listOf("Class c1"), probes.cleared)
        assertEquals(ProbeScreens.GRADES_LIST, probes.shown.name)
    }

    @Test
    fun `Three hidden stacks come back after the process ended once and twice`() = runApp {
        navigate { selectTab(Destinations.RubricsAndClasses) }
        RubricPart.entries.forEach { part ->
            navigate { selectPart(part) }
            enter("list of $part")
            navigate { open(routeOfPart.getValue(part)) }
            enter("screen of $part")
        }
        navigate { selectTab(Destinations.GradeScaleCalculator) }

        repeat(2) {
            endProcessAndReopen()
            assertEquals(ProbeScreens.CALCULATOR, probes.shown.name)
        }

        navigate { selectTab(Destinations.RubricsAndClasses) }
        assertEquals(RubricPart.Classes, controller.state.part)
        RubricPart.entries.forEach { part ->
            navigate { selectPart(part) }
            assertRestored(screenOfPart.getValue(part), "screen of $part")
            navigate { back() }
            assertRestored(if (part == RubricPart.Evaluations) ProbeScreens.EVALUATIONS_WITH_OPEN_RUBRIC else part.name, "list of $part")
        }
    }

    @Test
    fun `A route removed from a restored hidden stack does not leave its state behind`() = runApp {
        val route = EditRubricRoute("r1")
        navigate {
            selectTab(Destinations.RubricsAndClasses)
            open(route)
        }
        enter("old")
        navigate { selectTab(Destinations.GradeScaleList) }
        endProcessAndReopen()

        navigate { close(route) }
        navigate {
            selectTab(Destinations.RubricsAndClasses)
            open(route)
        }

        assertRestored("${ProbeScreens.EDITOR} r1", "")
    }

    private fun NavTestScope.enter(text: String) {
        test.runOnIdle {
            probes.shown.saveText(text)
            probes.shown.viewModel.savedStateHandle[KEY] = text
        }
        test.waitForIdle()
    }

    private fun assertKept(expected: ProbeScreen) {
        assertSame(expected.viewModel, probes.shown.viewModel)
        assertEquals("text of ${expected.name}", probes.shown.savedText)
    }

    private fun assertRestored(name: String, text: String) {
        assertEquals(name, probes.shown.name)
        assertEquals(text, probes.shown.savedText)
        assertEquals(text, probes.shown.viewModel.savedStateHandle.get<String>(KEY).orEmpty())
    }

    /** The test and the app in one receiver, so the tests read as plain steps. */
    private inner class NavTestScope(val test: ComposeUiTest) {
        val controller get() = app.controller

        fun navigate(change: AppNavController.() -> Unit) = with(app) { test.navigate(change) }

        fun endProcessAndReopen() = with(app) { test.endProcessAndReopen() }
    }

    private fun runApp(block: NavTestScope.() -> Unit) = app.run { NavTestScope(this).block() }

    private companion object {
        const val KEY = "text"
    }
}
