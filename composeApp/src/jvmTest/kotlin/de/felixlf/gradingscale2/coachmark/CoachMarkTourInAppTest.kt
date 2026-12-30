package de.felixlf.gradingscale2.coachmark

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen.GradeScaleList
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.TestGradeScales
import de.felixlf.gradingscale2.navigation.walk
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarksOf
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val LIST_MARK = "Pick your grade scale here. Several are already included."
private const val CALCULATOR_MARK = "Start with the exam's total points."

/** The help marks as a teacher meets them in the real app: once by themselves, and with the "?". */
@OptIn(ExperimentalTestApi::class)
class CoachMarkTourInAppTest {
    private val allScreens = CoachMarkScreen.entries.toSet()
    private val bothSeen = setOf(GradeScaleList, CoachMarkScreen.GradeScaleCalculator)

    private fun CoachMarkTestWorld.walk(widthDp: Int = 400, heightDp: Int = 900, steps: PathSteps.(ComposeUiTest) -> Unit) =
        NavTestApp(modules).walk(widthDp, heightDp, steps = steps)

    private fun ComposeUiTest.assertNoMark() = onNodeWithText("1 of 3").assertDoesNotExist()

    @Test
    fun `The first visit starts the marks and the next start of the app does not`() {
        val world = CoachMarkTestWorld()
        world.walk { test ->
            test.onNodeWithText(LIST_MARK).assertIsDisplayed()
            tapText("Next")
            tapText("Next")
            assertEquals(emptySet(), world.seen.value)
            tapText("Done")
            assertEquals(setOf(GradeScaleList), world.seen.value)
        }
        world.walk { test -> test.assertNoMark() }
    }

    @Test
    fun `A quick double tap on Next skips no mark`() = allScreens.filter { coachMarksOf(it).size > 1 }.forEach { screen ->
        listOf(400 to 900, 1280 to 800, 400 to 420, 800 to 360).forEach { (width, height) ->
            val seen = allScreens - screen
            val modules = if (screen.isOfAPart) CoachMarkPartsWorld(seen).modules else CoachMarkTestWorld(seen).modules
            NavTestApp(modules).walk(width, height) { test ->
                showScreen(screen)

                test.onNodeWithText("Next").performTouchInput { repeat(2) { click() } }

                test.onNodeWithText("2 of ${coachMarksOf(screen).size}").assertIsDisplayed()
            }
        }
    }

    @Test
    fun `Skip is only for this screen, and coming back starts nothing`() {
        val world = CoachMarkTestWorld()
        world.walk { test ->
            tapText("Skip")
            assertEquals(setOf(GradeScaleList), world.seen.value)

            tapTab("Calculator")
            test.onNodeWithText(CALCULATOR_MARK).assertIsDisplayed()
            tapText("Skip")
            assertEquals(bothSeen, world.seen.value)

            tapTab("Grades List")
            test.assertNoMark()
            tapTab("Calculator")
            test.assertNoMark()
        }
    }

    @Test
    fun `Without grade scales there is nothing to explain until the first one arrives`() {
        val world = CoachMarkTestWorld(scales = persistentListOf())
        world.walk { test ->
            test.assertNoMark()
            test.onNodeWithContentDescription("Help").assertDoesNotExist()

            test.runOnIdle { world.scales.value = persistentListOf(TestGradeScales.first) }
            test.waitForIdle()

            test.onNodeWithText(LIST_MARK).assertIsDisplayed()
        }
    }

    @Test
    fun `The calculator explains itself once a scale is chosen`() =
        CoachMarkTestWorld(seenAtStart = setOf(GradeScaleList), lastSelectedId = null).walk { test ->
            tapTab("Calculator")
            test.assertNoMark()
            test.onNodeWithContentDescription("Help").assertDoesNotExist()

            tap(test.onAllNodesWithText("Select a grade scale").onFirst())
            tap(test.onAllNodesWithText("Scale first").onLast())

            test.onNodeWithText(CALCULATOR_MARK).assertIsDisplayed()
        }

    @Test
    fun `The screen below a mark is only a picture`() = CoachMarkTestWorld().walk { test ->
        // Not in the tree that a screen reader reads.
        test.onAllNodes(hasText("Calculator") or hasContentDescription("Calculator")).assertCountEquals(0)

        val tab = test.onAllNodes(hasText("Calculator") or hasContentDescription("Calculator"), useUnmergedTree = true)
            .onFirst().fetchSemanticsNode().boundsInRoot.center
        test.onNode(isRoot()).performTouchInput { click(tab) }
        test.waitForIdle()
        assertEquals(Destinations.GradeScaleList, state.tab)

        val focusedOutside = isFocused() and !hasAnyDescendant(hasText("Skip") or hasText("Next"))
        repeat(5) {
            test.onNode(isRoot()).performKeyInput { pressKey(Key.Tab) }
            test.waitForIdle()
            test.onAllNodes(focusedOutside, useUnmergedTree = true).assertCountEquals(0)
        }
        test.onNodeWithText(LIST_MARK).assertIsDisplayed()
    }

    @Test
    fun `Back and Esc close the marks and nothing else`() = listOf<PathSteps.() -> Unit>({ back() }, { escape() }).forEach { leave ->
        val world = CoachMarkTestWorld(seenAtStart = setOf(GradeScaleList))
        val app = NavTestApp(world.modules)
        app.walk { test ->
            tapTab("Calculator")
            tapText("Next")

            leave()

            test.onNodeWithText("2 of 3").assertDoesNotExist()
            assertEquals(bothSeen, world.seen.value)
            assertEquals(Destinations.GradeScaleCalculator, state.tab)
            back()
            assertEquals(Destinations.GradeScaleList, state.tab)
            assertEquals(0, app.systemKeys.leftAppCount)
        }
    }

    @Test
    fun `Another window size keeps the step`() = CoachMarkTestWorld().walk { test ->
        tapText("Next")
        listOf(1280 to 800, 800 to 360, 400 to 900).forEach { (width, height) ->
            resizeWindow(width, height)
            listOf("2 of 3", "Next").forEach { test.assertWholeInWindow(it, width, height) }
        }
    }

    /** Not assertIsDisplayed: after a resize it still measures with the first size of the window. */
    private fun ComposeUiTest.assertWholeInWindow(text: String, width: Int, height: Int) {
        val bounds = onNodeWithText(text).getUnclippedBoundsInRoot()
        val isInside = bounds.left >= 0.dp && bounds.top >= 0.dp && bounds.right <= width.dp && bounds.bottom <= height.dp
        assertTrue(isInside && bounds.width > 0.dp && bounds.height > 0.dp, "$text at $bounds in $width x $height")
    }

    @Test
    fun `The help button with an open keyboard takes the focus from the field`() {
        val app = NavTestApp(CoachMarkTestWorld(seenAtStart = bothSeen).modules)
        app.walk { test ->
            val field = hasSetTextAction() and hasText("Total Points")
            test.onNode(field).requestFocus()
            app.keyboardHeight = 300
            test.waitForIdle()

            tapNamed("Help")

            test.onNodeWithText(LIST_MARK).assertIsDisplayed()
            tapText("Skip")
            test.onNode(field).assertIsNotFocused()
        }
    }

    @Test
    fun `When the system ended the app in between, the marks start again`() {
        val app = NavTestApp(CoachMarkTestWorld().modules)
        app.walk { test ->
            tapText("Next")

            with(app) { test.endProcessAndReopen() }

            test.onNodeWithText("1 of 3").assertIsDisplayed()
        }
    }

    @Test
    fun `The help button shows the marks again as often as it is pressed`() = CoachMarkTestWorld(seenAtStart = bothSeen).walk { test ->
        test.assertNoMark()
        repeat(2) {
            tapNamed("Help")
            tapText("Next")
            tapText("Skip")
        }
        tapNamed("Help")
        test.onNodeWithText("1 of 3").assertIsDisplayed()
    }
}
