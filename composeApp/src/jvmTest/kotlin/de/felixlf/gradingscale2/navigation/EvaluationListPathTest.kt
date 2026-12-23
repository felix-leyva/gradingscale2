package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import kotlin.test.Test
import kotlin.test.assertEquals

/** The ways out of the evaluation list and back, with the real screens. */
@OptIn(ExperimentalTestApi::class)
class EvaluationListPathTest {
    private val app = NavTestApp(EvaluationTestWorld("Anna", "Ben").modules)
    private val list = EvaluationListRoute(RUBRIC_ID)
    private val evaluation = EvaluationRoute(EVALUATION_ID)

    @Test
    fun `The button of a row opens the next student with the evaluation below`() = app.run {
        openList()
        onNodeWithContentDescription("Start $EVALUATION_NAME, 9b, with Anna").performClick()
        waitForIdle()
        assertStack(list, evaluation, GradeStudentRoute(EVALUATION_ID, "Anna"))
        onNode(hasText("Anna") and isHeading()).assertIsDisplayed()

        onNodeWithContentDescription("Back to $EVALUATION_NAME").performClick()
        waitForIdle()
        onNodeWithContentDescription("Back to evaluations").performClick()
        waitForIdle()
        assertStack(list)
    }

    @Test
    fun `The row opens the evaluation`() = app.run {
        openList()
        onNodeWithText(EVALUATION_NAME).performClick()
        waitForIdle()
        assertStack(list, evaluation)
        onNodeWithText("Students of 9b").assertIsDisplayed()
    }

    @Test
    fun `The chosen class is still chosen after the process ended while the tab was hidden`() = app.run {
        openList()
        onNode(hasText("9b") and isSelectable()).performClick()
        waitForIdle()
        with(app) { navigate { selectTab(Destinations.GradeScaleList) } }

        with(app) { repeat(2) { endProcessAndReopen() } }
        with(app) { navigate { selectTab(Destinations.Rubrics) } }

        onNode(hasText("9b") and isSelectable()).assertIsSelected()
    }

    private fun assertStack(vararg routes: NavKey) = assertEquals(routes.toList(), app.controller.state.rubrics.toList())

    private fun ComposeUiTest.openList() = with(app) {
        navigate {
            selectTab(Destinations.Rubrics)
            open(list)
        }
    }
}
