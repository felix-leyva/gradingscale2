package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** What happens to the screens (ViewModel, SavedStateHandle, rememberSaveable) when their tab or route is left. */
@OptIn(ExperimentalTestApi::class)
class HiddenStackTest {
    private val probes = ProbeScreens()
    private val app = NavTestApp(listOf(probes.module))

    @Test
    fun `A tab change keeps the screens of both stacks`() = runApp {
        val kept = listOf<Pair<Destinations, AppNavController.() -> Unit>>(
            Destinations.Rubrics to {},
            Destinations.Rubrics to { open(EditRubricRoute("r1")) },
            Destinations.Classes to {},
            Destinations.Classes to { open(ClassRoute("c1")) },
        ).associate { (tab, change) ->
            navigate {
                selectTab(tab)
                change()
            }
            enter("text of ${probes.shown.name}")
            controller.current to probes.shown
        }

        Destinations.entries.forEach { navigate { selectTab(it) } }

        listOf(Destinations.Rubrics, Destinations.Classes).forEach { tab ->
            navigate { selectTab(tab) }
            assertKept(kept.getValue(controller.current))
            navigate { back() }
            assertKept(kept.getValue(controller.current))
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
            listOf(Destinations.Rubrics, Destinations.Classes, Destinations.GradeScaleList).forEach { nextTab ->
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
    fun `A route removed from a hidden stack is cleared and opens empty again`() = runApp {
        navigate {
            selectTab(Destinations.Rubrics)
            open(EditRubricRoute("r1"))
        }
        navigate { open(CreateRubricRoute) }
        enter("old")
        val removed = probes.shown.viewModel
        navigate { selectTab(Destinations.GradeScaleCalculator) }
        assertEquals(emptyList(), probes.cleared)

        navigate { close(CreateRubricRoute) }

        assertEquals(listOf(ProbeScreens.WIZARD), probes.cleared)
        assertEquals(ProbeScreens.CALCULATOR, probes.shown.name)
        navigate { selectTab(Destinations.Rubrics) }
        assertEquals("${ProbeScreens.EDITOR} r1", probes.shown.name)
        navigate { open(CreateRubricRoute) }
        assertNotSame(removed, probes.shown.viewModel)
        assertEquals("", probes.shown.savedText)
        assertEquals(null, probes.shown.viewModel.savedStateHandle.get<String>(KEY))
    }

    @Test
    fun `Back clears the screen that is left and nothing else`() = runApp {
        navigate {
            selectTab(Destinations.Classes)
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
    fun `A hidden stack comes back after the process ended once and twice`() = runApp {
        navigate {
            selectTab(Destinations.Rubrics)
            open(EditRubricRoute("r1"))
        }
        enter("editor")
        navigate {
            selectTab(Destinations.Classes)
            open(ClassRoute("c1"))
        }
        enter("class")
        navigate { selectTab(Destinations.GradeScaleCalculator) }

        repeat(2) {
            endProcessAndReopen()
            assertEquals(ProbeScreens.CALCULATOR, probes.shown.name)
        }

        navigate { selectTab(Destinations.Rubrics) }
        assertRestored("${ProbeScreens.EDITOR} r1", "editor")
        navigate { selectTab(Destinations.Classes) }
        assertRestored("Class c1", "class")
    }

    @Test
    fun `A route removed from a restored hidden stack does not leave its state behind`() = runApp {
        navigate {
            selectTab(Destinations.Rubrics)
            open(EditRubricRoute("r1"))
        }
        enter("old")
        navigate { selectTab(Destinations.GradeScaleList) }
        endProcessAndReopen()

        navigate { close(EditRubricRoute("r1")) }
        navigate {
            selectTab(Destinations.Rubrics)
            open(EditRubricRoute("r1"))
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
