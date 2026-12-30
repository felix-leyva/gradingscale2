package de.felixlf.gradingscale2.coachmark

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.walk
import de.felixlf.gradingscale2.uicomponents.coachmark.COACH_MARK_CUT_OUT_TAG
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarksOf
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** From this width the scales have a pane of their own beside the screen. */
private const val LIST_PANE_FROM_WIDTH = 840

/**
 * Every help mark points at the control that its sentence explains, in every layout of the app (#351). The controls are
 * looked up here a second time, by what a teacher sees, so this fails when an element moves away from its mark. Then update
 * the mark: its target, its sentence in the three languages, and this test.
 */
@OptIn(ExperimentalTestApi::class)
class CoachMarkTargetsTest {
    /** Phone, small phone, phone on its side, tablet with a rail, desktop with the list pane. */
    private val windows = listOf(400 to 900, 320 to 640, 800 to 360, 700 to 900, 1280 to 800)

    /** Without `else`: a new target does not compile until it is said here what it shows. */
    private fun controlsOf(target: CoachMarkTarget, hasListPane: Boolean): List<SemanticsMatcher> = when (target) {
        // In the pane only the other scale: the selected one is also the title of the screen.
        CoachMarkTarget.GradeScaleSelector -> if (hasListPane) texts("Grade Scales", "Scale second") else texts("Select a grade scale")
        CoachMarkTarget.GradeScaleTotalPoints -> texts("Total Points")
        CoachMarkTarget.MainNavigation -> listOf("Calculator", "Rubrics & Classes").map { hasText(it) or hasContentDescription(it) }
        CoachMarkTarget.CalculatorTotalPoints -> texts("Total points")
        CoachMarkTarget.CalculatorInputs -> texts("Points", "Percentage", "Grade Name")
        CoachMarkTarget.CalculatorQuickAdjust -> texts("Quick Adjust", "-0.5", "+1.0")
    }

    private fun texts(vararg texts: String) = texts.map { hasText(it) }

    private fun tabOf(screen: CoachMarkScreen) = when (screen) {
        CoachMarkScreen.GradeScaleList -> Destinations.GradeScaleList
        CoachMarkScreen.GradeScaleCalculator -> Destinations.GradeScaleCalculator
    }

    @Test
    fun `The marks of Grades List point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.GradeScaleList)

    @Test
    fun `The marks of the calculator point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.GradeScaleCalculator)

    private fun assertMarksPointAtTheirControls(screen: CoachMarkScreen) = windows.forEach { (width, height) ->
        val app = NavTestApp(CoachMarkTestWorld(seenAtStart = CoachMarkScreen.entries.toSet()).modules)
        app.walk(width, height) { test ->
            go { selectTab(tabOf(screen)) }
            tapNamed("Help")
            val marks = coachMarksOf(screen)
            marks.forEachIndexed { index, mark ->
                test.onNodeWithText(runBlocking { getString(mark.text) }).assertIsDisplayed()
                controlsOf(mark.target, hasListPane = width >= LIST_PANE_FROM_WIDTH).forEach { control ->
                    test.assertInCutOut(control, case = "${mark.target} in $width x $height")
                }
                tapText(if (index == marks.lastIndex) "Done" else "Next")
            }
            test.onNodeWithTag(COACH_MARK_CUT_OUT_TAG).assertDoesNotExist()
        }
    }

    /** The covered screen is only in the unmerged tree. What is scrolled out of a rail or a small window has no size. */
    private fun ComposeUiTest.assertInCutOut(control: SemanticsMatcher, case: String) {
        val cutOut = onNodeWithTag(COACH_MARK_CUT_OUT_TAG).fetchSemanticsNode().boundsInRoot
        val found = onAllNodes(control, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.filterNot { it.isEmpty }
        assertTrue(found.isNotEmpty(), "Nothing to see of ${control.description}, $case")
        assertEquals(emptyList(), found.filterNot { it.isIn(cutOut) }, "${control.description} outside of $cutOut, $case")
    }

    /** One pixel for the rounding of the cut-out. */
    private fun Rect.isIn(cutOut: Rect): Boolean = cutOut.inflate(1f).let { room ->
        left >= room.left && top >= room.top && right <= room.right && bottom <= room.bottom
    }
}
