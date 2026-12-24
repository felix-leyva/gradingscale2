package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.CLASS_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_ID
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.EVALUATION_NAME
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The one way through grading (#68): class → evaluation → student and back, with the real screens. */
@OptIn(ExperimentalTestApi::class)
class GradingPathTest {
    private val world = EvaluationTestWorld("Anna", "Ben", "Clara")
    private val app = NavTestApp(world.modules)
    private val evaluationOfTheClass = listOf(ClassRoute(CLASS_ID), EvaluationRoute(EVALUATION_ID))

    @Test
    fun `Edit class opens a window and changes no stack`() = app.run {
        openEvaluation()

        onNodeWithText("Edit class").performClick()
        waitForIdle()

        onAllNodes(isDialog()).assertCountEquals(1)
        assertEquals(evaluationOfTheClass, app.controller.state.classes)
        onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("9c")
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()

        onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals("9c", world.schoolClass.value.name)
        onNodeWithText("Students of 9c").assertIsDisplayed()
        assertEquals(evaluationOfTheClass, app.controller.state.classes)
    }

    /** The class page below was left with the old name in its field, which must not be written back. */
    @Test
    fun `The class page below shows the new name after Back`() = listOf(false, true).forEach { processEnds ->
        world.schoolClass.value = world.schoolClass.value.copy(name = "9b")
        NavTestApp(world.modules).let { app ->
            app.run {
                openEvaluation(app)
                onNodeWithText("Edit class").performClick()
                onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("9c")
                onNodeWithContentDescription("Close").performClick()
                waitForIdle()
                if (processEnds) with(app) { endProcessAndReopen() }

                onNodeWithContentDescription("Back to 9c").performClick()
                waitForIdle()

                assertEquals(ClassRoute(CLASS_ID), app.controller.current)
                onNode(hasText("9c") and isHeading()).assertIsDisplayed()
                onNode(hasSetTextAction() and hasText("9c")).assertIsDisplayed()
                assertEquals("9c", world.schoolClass.value.name)
                onNodeWithContentDescription("Back to classes").performClick()
                waitForIdle()
                assertEquals(Destinations.Classes, app.controller.current)
            }
        }
    }

    @Test
    fun `The student reached with Next is there after the process ended and Back is the evaluation`() = app.run {
        openStudentReachedWithNext()

        with(app) { repeat(2) { endProcessAndReopen() } }

        assertStudentThenEvaluation("Ben")
    }

    /** What a hidden screen would save only when Android asks for it is lost: the student must be saved with the tap. */
    @Test
    fun `The student reached with Next is there after the process ended while the tab was hidden`() = app.run {
        openStudentReachedWithNext()
        with(app) { navigate { selectTab(Destinations.GradeScaleList) } }

        with(app) { repeat(2) { endProcessAndReopen() } }
        with(app) { navigate { selectTab(Destinations.Classes) } }

        assertStudentThenEvaluation("Ben")
    }

    @Test
    fun `A restored student who has left the class is not replaced by another one`() = app.run {
        openStudentReachedWithNext()
        world.schoolClass.value = world.schoolClass.value.copy(studentIds = persistentListOf("Anna", "Clara"))

        with(app) { endProcessAndReopen() }

        onNodeWithText("This student is no longer in this evaluation.").assertIsDisplayed()
        onNodeWithText("Anna").assertDoesNotExist()
        onNodeWithContentDescription("Next student").performClick()
        waitForIdle()
        assertStudentThenEvaluation("Anna")
    }

    private fun ComposeUiTest.openEvaluation(app: NavTestApp = this@GradingPathTest.app) {
        with(app) {
            navigate {
                selectTab(Destinations.Classes)
                open(ClassRoute(CLASS_ID))
            }
        }
        onNodeWithText(EVALUATION_NAME).performClick()
        waitForIdle()
        assertEquals(evaluationOfTheClass, app.controller.state.classes)
    }

    private fun ComposeUiTest.openStudentReachedWithNext() {
        openEvaluation()
        onNodeWithText("Start grading").performClick()
        waitForIdle()
        onNode(hasText("Anna") and isHeading()).assertIsDisplayed()
        onNodeWithContentDescription("Next student").performClick()
        waitForIdle()
        onNode(hasText("Ben") and isHeading()).assertIsDisplayed()
    }

    private fun ComposeUiTest.assertStudentThenEvaluation(name: String) {
        onNode(hasText(name) and isHeading()).assertIsDisplayed()
        onNodeWithContentDescription("Back to $EVALUATION_NAME").performClick()
        waitForIdle()
        assertEquals(evaluationOfTheClass, app.controller.state.classes)
        onNodeWithText("Start grading").assertIsDisplayed()
    }
}
