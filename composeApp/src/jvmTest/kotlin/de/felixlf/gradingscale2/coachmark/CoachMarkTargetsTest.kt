package de.felixlf.gradingscale2.coachmark

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.walk
import de.felixlf.gradingscale2.uicomponents.coachmark.COACH_MARK_CUT_OUT_TAG
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarksOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.koin.core.module.Module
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

    /** More than any of the windows shows at once. */
    private val manyPartialGrades = List(15) { WeightedGrade(percentage = 0.8, weight = 2.0, uuid = "w$it") }.toImmutableList()

    private val allSeen = CoachMarkScreen.entries.toSet()
    private val isInTab = isSelectable() or hasAnyAncestor(isSelectable())

    /**
     * Without `else`: a new target does not compile until it is said here what it shows. [hasContent] = there are partial
     * grades, or a rubric to evaluate with.
     */
    private fun controlsOf(target: CoachMarkTarget, hasListPane: Boolean, hasContent: Boolean) = when (target) {
        // In the pane only the other scale: the selected one is also the title of the screen.
        CoachMarkTarget.GradeScaleSelector, CoachMarkTarget.WeightedGradeScale ->
            if (hasListPane) texts("Grade Scales", "Scale second") else texts("Select a grade scale")

        CoachMarkTarget.GradeScaleTotalPoints -> texts("Total Points")
        CoachMarkTarget.MainNavigation -> names("Calculator", "Rubrics & Classes")
        CoachMarkTarget.CalculatorTotalPoints -> texts("Total points")
        CoachMarkTarget.CalculatorInputs -> texts("Points", "Percentage", "Grade Name")
        CoachMarkTarget.CalculatorQuickAdjust -> texts("Quick Adjust", "-0.5", "+1.0")
        CoachMarkTarget.WeightedAddGrade -> if (hasContent) names("Add Grade") else texts("Add First Grade")
        CoachMarkTarget.WeightedResult -> if (hasContent) texts("Total weight: 30") else texts("Add partial grades below")
        // The names are also titles of the screens.
        CoachMarkTarget.RubricParts -> names("Evaluations", "Rubrics", "Classes").map { it and isInTab }
        CoachMarkTarget.NewEvaluation -> names(if (hasContent) "New evaluation" else "New rubric")
        CoachMarkTarget.NewRubric -> names("New rubric")
        CoachMarkTarget.NewClass -> texts("New class")
        CoachMarkTarget.AllStudents -> texts("All students")
        CoachMarkTarget.ImportCountry -> texts("Filter by country")
        CoachMarkTarget.ImportList -> texts("Germany", "School scale")
    }

    private fun texts(vararg texts: String): List<SemanticsMatcher> = texts.map { hasText(it) }

    /** For what is only an icon in some of the windows. */
    private fun names(vararg names: String): List<SemanticsMatcher> = names.map { hasText(it) or hasContentDescription(it) }

    @Test
    fun `The marks of Grades List point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.GradeScaleList)

    @Test
    fun `The marks of the calculator point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.GradeScaleCalculator)

    @Test
    fun `The marks of the weighted calculator point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.WeightedGradeCalculator)

    @Test
    fun `With many partial grades the marks of the weighted calculator point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.WeightedGradeCalculator, manyPartialGrades)

    @Test
    fun `The marks of Evaluations point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.Evaluations, hasContent = true) { CoachMarkPartsWorld(allSeen).modules }

    @Test
    fun `Without a rubric the marks of Evaluations point at the button that starts one`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.Evaluations, hasContent = false) {
            CoachMarkPartsWorld(allSeen).withoutRubricAndEvaluation().modules
        }

    @Test
    fun `The mark of Rubrics points at its control in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.Rubrics, hasContent = true) { CoachMarkPartsWorld(allSeen).modules }

    @Test
    fun `The marks of Classes point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.Classes, hasContent = true) { CoachMarkPartsWorld(allSeen).modules }

    @Test
    fun `With many classes the marks of Classes point at their controls in every window`() =
        assertMarksPointAtTheirControls(CoachMarkScreen.Classes, hasContent = true) {
            CoachMarkPartsWorld(allSeen).withManyClasses().modules
        }

    @Test
    fun `The marks of Import point at their controls in every window`() = assertMarksPointAtTheirControls(CoachMarkScreen.Import)

    private fun assertMarksPointAtTheirControls(
        screen: CoachMarkScreen,
        partialGrades: ImmutableList<WeightedGrade> = persistentListOf(),
    ): Unit = assertMarksPointAtTheirControls(screen, hasContent = partialGrades.isNotEmpty()) {
        CoachMarkTestWorld(seenAtStart = allSeen, weightedGrades = partialGrades).modules
    }

    private fun assertMarksPointAtTheirControls(
        screen: CoachMarkScreen,
        hasContent: Boolean,
        newWorld: () -> List<Module>,
    ): Unit = windows.forEach { (width, height) ->
        NavTestApp(newWorld()).walk(width, height) { test ->
            showScreen(screen)
            tapNamed("Help")
            val marks = coachMarksOf(screen)
            marks.forEachIndexed { index, mark ->
                test.onNodeWithText(runBlocking { getString(mark.text) }).assertIsDisplayed()
                controlsOf(mark.target, width >= LIST_PANE_FROM_WIDTH, hasContent).forEach { control ->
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
