package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.NEW_EVALUATION_ID
import kotlin.test.Test
import kotlin.test.assertEquals

/** The ways out of the evaluation list and back, with the real screens. */
@OptIn(ExperimentalTestApi::class)
class EvaluationListPathTest {
    private val world = EvaluationTestWorld("Anna", "Ben")
    private val app = NavTestApp(world.modules)
    private val evaluation = EvaluationRoute(EVALUATION_ID)

    @Test
    fun `The button of a row opens the next student with the evaluation below`() = app.run {
        openList()
        onNodeWithContentDescription("Start $EVALUATION_NAME, 9b, with Anna").performClick()
        waitForIdle()
        assertStack(evaluation, GradeStudentRoute(EVALUATION_ID, "Anna"))
        onNode(hasText("Anna") and isHeading()).assertIsDisplayed()

        onNodeWithContentDescription("Back to $EVALUATION_NAME").performClick()
        waitForIdle()
        onNodeWithContentDescription("Back to evaluations").performClick()
        waitForIdle()
        assertStack()
        onNode(hasText("Evaluations") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun `The row opens the evaluation`() = app.run {
        openList()
        onNodeWithText(EVALUATION_NAME).performClick()
        waitForIdle()
        assertStack(evaluation)
        onNodeWithText("Students of 9b").assertIsDisplayed()
    }

    @Test
    fun `The chosen class is still chosen after the process ended while the tab was hidden`() = app.run {
        openList()
        onNode(hasText("9b") and isSelectable()).performClick()
        waitForIdle()
        with(app) { navigate { selectTab(Destinations.GradeScaleList) } }

        with(app) { repeat(2) { endProcessAndReopen() } }
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }

        onNode(hasText("9b") and isSelectable()).assertIsSelected()
    }

    @Test
    fun `A new evaluation is in the list although another filter was chosen`() {
        world.hasArchivedEvaluation = true
        app.run {
            openList()
            onNodeWithText("Archived").performClick()
            waitForIdle()
            onNodeWithText(EVALUATION_NAME).assertDoesNotExist()

            onNodeWithContentDescription("New evaluation").performClick()
            waitForIdle()
            onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("Term 2 oral")
            onNodeWithContentDescription("Rubric").performClick()
            waitForIdle()
            onNodeWithText("Oral exam").performClick()
            waitForIdle()
            onNode(hasText("9b") and isSelectable() and hasAnyAncestor(isDialog())).performClick()
            onNodeWithText("Start grading").performClick()
            waitForIdle()
            assertStack(EvaluationRoute(NEW_EVALUATION_ID), GradeStudentRoute(NEW_EVALUATION_ID, "Anna"))

            with(app) { repeat(2) { navigate { back() } } }
            onNodeWithText("Term 2 oral").assertIsDisplayed()
            onNode(hasText("9b") and isSelectable()).assertIsSelected()
        }
    }

    private fun assertStack(vararg routes: NavKey) = assertEquals(routes.toList(), app.controller.state.evaluations.toList())

    private fun ComposeUiTest.openList() = with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
}
