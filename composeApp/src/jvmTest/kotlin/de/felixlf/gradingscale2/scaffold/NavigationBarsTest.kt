package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.ProbeScreens
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.allRoutes
import de.felixlf.gradingscale2.navigation.partOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Bars and rails around the real host of all screens: where they show, and what is lit. */
@OptIn(ExperimentalTestApi::class)
class NavigationBarsTest {
    private val app = NavTestApp(listOf(ProbeScreens().module), showsBars = true)

    /** Two bars, a rail with labels, one with icons, two rails, and split screen. */
    private val windows = listOf(360 to 640, 700 to 900, 1280 to 800, 1280 to 560, 640 to 360, 360 to 400)

    private fun onEveryNavigation(block: ComposeUiTest.() -> Unit) = windows.forEach { (width, height) ->
        NavTestApp(listOf(ProbeScreens().module), showsBars = true).also { current = it }.run(width, height, block = block)
    }

    private var current = app
    private val state get() = current.controller.state

    private fun ComposeUiTest.go(change: AppNavController.() -> Unit) = with(current) { navigate(change) }

    private fun ComposeUiTest.tabs(): SemanticsNodeInteractionCollection = onAllNodes(isSelectable())

    private fun ComposeUiTest.tab(name: String): SemanticsNodeInteraction =
        onNode(isSelectable() and (hasText(name) or hasContentDescription(name)))

    private fun ComposeUiTest.assertLit(vararg names: String) {
        assertEquals(names.size, onAllNodes(isSelectable() and isSelected()).fetchSemanticsNodes().size, "lit items")
        names.forEach { tab(it).assertIsSelected() }
    }

    @Test
    fun `Every list has five tabs and three parts with its own part lit`() = onEveryNavigation {
        go { selectTab(Destinations.RubricsAndClasses) }
        RubricPart.entries.reversed().forEach { part ->
            go { selectPart(part) }
            assertEquals(Destinations.entries.size + RubricPart.entries.size, tabs().fetchSemanticsNodes().size)
            assertLit(RUBRICS_AND_CLASSES, part.name)
        }
    }

    @Test
    fun `The other four tabs have no parts`() = onEveryNavigation {
        TAB_NAMES.forEach { (tab, name) ->
            go { selectTab(tab) }
            assertEquals(Destinations.entries.size, tabs().fetchSemanticsNodes().size)
            assertLit(name)
        }
    }

    @Test
    fun `No deeper screen has a bar, and Back brings them back with the part of the screen lit`() = onEveryNavigation {
        allRoutes.forEach { route ->
            go { selectTab(Destinations.RubricsAndClasses) }
            open(route)
            assertEquals(0, tabs().fetchSemanticsNodes().size, "$route")

            repeat(if (route is GradeStudentRoute) 2 else 1) { go { back() } }

            assertLit(RUBRICS_AND_CLASSES, checkNotNull(partOf(route)).name)
        }
    }

    @Test
    fun `A tap on a part or a tab changes only what is lit`() = onEveryNavigation {
        go { selectTab(Destinations.RubricsAndClasses) }
        allRoutes.distinctBy(::partOf).forEach { route ->
            open(route)
            go { selectTab(Destinations.GradeScaleList) }
            go { selectTab(Destinations.RubricsAndClasses) }
            go { close(route) }
        }
        val before = state
        RubricPart.entries.forEach { part ->
            repeat(2) { tap(part.name) }
            assertEquals(before.copy(part = part), state)
        }
        tap(RUBRICS_AND_CLASSES)
        assertEquals(before.copy(part = RubricPart.Classes), state)

        tap("Calculator")
        assertEquals(before.copy(tab = Destinations.GradeScaleCalculator, part = RubricPart.Classes), state)
        tap(RUBRICS_AND_CLASSES)
        assertLit(RUBRICS_AND_CLASSES, "Classes")
    }

    @Test
    fun `On a phone the main bar gives its labels up for the parts`() = app.run(widthDp = 360, heightDp = 640) {
        current = app
        tab("Grades List").assertHeightIsEqualTo(80.dp)
        // Not by a tap: the mouse would stay on the icon and show its name in a tooltip.
        go { selectTab(Destinations.RubricsAndClasses) }
        tab("Grades List").assertHeightIsEqualTo(56.dp)
        onNode(hasText(RUBRICS_AND_CLASSES)).assertDoesNotExist()
        tab("Evaluations").assertHeightIsEqualTo(48.dp)
    }

    private fun ComposeUiTest.open(route: NavKey) =
        go { if (route is GradeStudentRoute) openGrading(route.evaluationId, route.studentId) else open(route) }

    private fun ComposeUiTest.tap(name: String) {
        tab(name).performClick()
        waitForIdle()
    }

    private companion object {
        const val RUBRICS_AND_CLASSES = "Rubrics & Classes"
        val TAB_NAMES = mapOf(
            Destinations.GradeScaleList to "Grades List",
            Destinations.GradeScaleCalculator to "Calculator",
            Destinations.WeightedGradeCalculator to "Weighted Calculator",
            Destinations.GradeImporter to "Grade Importer",
        )
    }
}
