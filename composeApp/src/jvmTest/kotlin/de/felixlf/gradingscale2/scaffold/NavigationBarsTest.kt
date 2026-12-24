package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.ProbeScreens
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.allRoutes
import de.felixlf.gradingscale2.navigation.isEditing
import de.felixlf.gradingscale2.navigation.partOf
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Bars and rails around the real host of all screens: where they show, and what is lit. */
@OptIn(ExperimentalTestApi::class)
class NavigationBarsTest {
    private val app = NavTestApp(listOf(ProbeScreens().module))

    /** Two bars, a rail with labels, one with icons, two rails, and split screen. */
    private val windows = listOf(360 to 640, 700 to 900, 1280 to 800, 1280 to 560, 640 to 360, 360 to 400)

    private fun onEveryNavigation(block: ComposeUiTest.() -> Unit) = windows.forEach { (width, height) ->
        NavTestApp(listOf(ProbeScreens().module)).also { current = it }.run(width, height, block = block)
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
    fun `Every deeper screen has five tabs and three parts with the part that owns it lit`() = onEveryNavigation {
        allRoutes.forEach { route ->
            go { selectTab(Destinations.RubricsAndClasses) }
            open(route)
            assertEquals(Destinations.entries.size + RubricPart.entries.size, tabs().fetchSemanticsNodes().size, "$route")
            assertLit(RUBRICS_AND_CLASSES, checkNotNull(partOf(route)).name)
        }
    }

    @Test
    fun `The parts have the editing colour exactly on the screens that edit, the main tabs never`() = onEveryNavigation {
        go { selectTab(Destinations.RubricsAndClasses) }
        val lists = RubricPart.entries.associateWith { part ->
            go { selectPart(part) }
            backgroundOf(RubricPart.entries.first { it != part }.name)
        }
        val neutral = lists.values.toSet().single()
        val mainBar = backgroundOf("Calculator")
        allRoutes.forEach { route ->
            open(route)
            val unlitPart = RubricPart.entries.first { it != partOf(route) }.name
            assertEquals(if (isEditing(route)) EDITING_CONTAINER else neutral, backgroundOf(unlitPart), "$route")
            assertEquals(mainBar, backgroundOf("Calculator"), "$route")
            if (route !is GradeStudentRoute) go { close(route) }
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
    fun `A tap on another part or tab never closes a screen, one on the lit part only outside of wizard and editor`() = onEveryNavigation {
        openEveryPart()
        val deep = state
        RubricPart.entries.forEach { from ->
            RubricPart.entries.filter { it != from }.forEach { to ->
                go { selectPart(from) }
                tap(to.name)
                assertEquals(deep.copy(part = to), state)
            }
        }
        tap("Calculator")
        tap(RUBRICS_AND_CLASSES)
        assertEquals(deep.copy(part = state.part), state)

        tap("Rubrics")
        repeat(2) { tap("Rubrics") }
        assertEquals(deep.copy(part = RubricPart.Rubrics), state)
        tap("Classes")
        tap("Classes")
        assertEquals(deep.copy(part = RubricPart.Classes, classes = persistentListOf()), state)
        tap("Evaluations")
        tap("Evaluations")
        assertEquals(deep.copy(part = RubricPart.Evaluations, classes = persistentListOf(), evaluations = persistentListOf()), state)
    }

    /** Two fingers, or a mouse button that bounces: the second tap still sees the bars of before the first one. */
    @Test
    fun `Of two taps in one frame the second closes nothing`() = onEveryNavigation {
        openEveryPart()
        go { selectPart(RubricPart.Rubrics) }
        val deep = state
        listOf(
            listOf("Classes", "Classes") to deep.copy(part = RubricPart.Classes),
            listOf("Evaluations", "Classes") to deep.copy(part = RubricPart.Classes),
            listOf("Classes", "Rubrics") to deep,
            listOf("Evaluations", "Rubrics") to deep,
        ).forEach { (names, expected) ->
            go { selectPart(RubricPart.Rubrics) }
            tapInOneFrame(names)
            assertEquals(expected, state, "$names")
        }
        go { selectPart(RubricPart.Classes) }
        tapInOneFrame(listOf("Evaluations", "Classes"))
        assertEquals(deep.copy(part = RubricPart.Classes), state)
        tapInOneFrame(listOf("Calculator", "Classes"))
        assertEquals(deep.copy(tab = Destinations.GradeScaleCalculator, part = RubricPart.Classes), state)
    }

    /** The evaluation with its student, the editor, and the class. */
    private fun ComposeUiTest.openEveryPart() {
        go { selectTab(Destinations.RubricsAndClasses) }
        go { open(EditRubricRoute("r1")) }
        go { open(ClassRoute("c1")) }
        go { openGrading("e1", "s1") }
    }

    private fun ComposeUiTest.tapInOneFrame(names: List<String>) {
        val clicks = names.map { name -> checkNotNull(tab(name).fetchSemanticsNode().config[SemanticsActions.OnClick].action) }
        runOnIdle { clicks.forEach { click -> click() } }
        waitForIdle()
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

    /** Beside the icon and the word. */
    private fun ComposeUiTest.backgroundOf(name: String): Color = tab(name).captureToImage().toPixelMap()[3, 2]

    private fun ComposeUiTest.open(route: NavKey) =
        go { if (route is GradeStudentRoute) openGrading(route.evaluationId, route.studentId) else open(route) }

    private fun ComposeUiTest.tap(name: String) {
        tab(name).performClick()
        waitForIdle()
    }

    private companion object {
        const val RUBRICS_AND_CLASSES = "Rubrics & Classes"

        /** The accent of the app in both themes (AC-8). */
        val EDITING_CONTAINER = Color(0xFF006A60)
        val TAB_NAMES = mapOf(
            Destinations.GradeScaleList to "Grades List",
            Destinations.GradeScaleCalculator to "Calculator",
            Destinations.WeightedGradeCalculator to "Weighted Calculator",
            Destinations.GradeImporter to "Grade Importer",
        )
    }
}
