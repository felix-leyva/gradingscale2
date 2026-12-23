package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricPreviewData
import de.felixlf.gradingscale2.features.rubric.editor.EditingRubricTopBar
import de.felixlf.gradingscale2.features.rubric.grading.GradingPhoneHeader
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingDesktopHeader
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingDesktopPreviewData
import de.felixlf.gradingscale2.features.rubric.students.EvaluationCallbacks
import de.felixlf.gradingscale2.features.rubric.students.EvaluationHeader
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.WizardHeader
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.BackTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalBackTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Titles say the name and what is being done with it; every arrow says where it leads (issue #68, AC-7). */
@OptIn(ExperimentalTestApi::class)
class TitlesTest {
    @Test
    fun `The editor says the rubric, that it is edited, and the save state`() {
        mapOf(
            SaveStatus.Saved to "· Saved",
            SaveStatus.Pending to "· Saving…",
            SaveStatus.Failed to "· Not saved",
        ).forEach { (status, text) ->
            runWith({ EditorTitle(EditRubricPreviewData.state(name = "Oral exam", saveStatus = status)) }) {
                onNodeWithText("Oral exam").assertIsDisplayed().assert(isHeading())
                onNodeWithText("Editing rubric").assertIsDisplayed()
                onNodeWithText(text).assertIsDisplayed()
                onNodeWithContentDescription("Back to rubrics").assertHasClickAction()
            }
        }
    }

    @Test
    fun `The editor says that the name is missing, but not for a deleted rubric`() {
        runWith({ EditorTitle(EditRubricPreviewData.state(name = "")) }) { onNodeWithText("Name missing").assert(isHeading()) }
        runWith({ EditorTitle(EditRubricPreviewData.missing) }) {
            onNodeWithText("Name missing").assertDoesNotExist()
            onNodeWithText("· Saved").assertDoesNotExist()
            onNodeWithText("Editing rubric").assert(isHeading())
        }
    }

    @Test
    fun `A long name at 200 percent text is on three lines and whole for a screen reader`() {
        val name = "Spanish oral exam of the first term, all classes of year 9 and 10"
        runWith({ EditorTitle(EditRubricPreviewData.state(name = name)) }, fontScale = 2f) {
            onNodeWithText(name).assertIsDisplayed()
            onNodeWithText("Editing rubric").assertIsDisplayed()
        }
        runWith({ EditorTitle(EditRubricPreviewData.state(name = "Spanish oral exam")) }, fontScale = 2f) {
            assertFalse(layoutOf("Spanish oral exam").hasVisualOverflow)
        }
    }

    @Test
    fun `The wizard says New rubric and the step`() = runWith({
        WizardHeader(step = WizardStep.Criteria, layout = CriteriaTreeLayout.Phone, onClose = {})
    }) {
        onNodeWithText("New rubric").assertIsDisplayed().assert(isHeading())
        onNodeWithText("Step 2 of 5 · Criteria").assertIsDisplayed()
    }

    @Test
    fun `The phone says who is graded and names the evaluation in the arrow`() = runWith({
        GradingPhoneHeader(uiState = GradingPreviewData.lena, onCommand = {}, onBack = {})
    }) {
        onNodeWithText("Grading · 9b · 4 of 6", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithContentDescription("Back to Spanish oral exam").assertHasClickAction()
    }

    @Test
    fun `A very long student name gets smaller letters and is never cut at normal text`() {
        mapOf("Lena Hoffmann" to false, "Christopher Weissmann" to false, LONG_STUDENT_NAME to true).forEach { (name, isSmall) ->
            runWith({
                GradingPhoneHeader(uiState = GradingPreviewData.lena.copy(studentName = name), onCommand = {}, onBack = {})
            }, width = 360) {
                val layout = layoutOf(name)
                assertEquals(isSmall, layout.getLineBottom(0) - layout.getLineTop(0) < 20f, name)
                assertFalse(layout.hasVisualOverflow)
            }
        }
    }

    @Test
    fun `The desktop says Grading and the path, and has one heading`() = runWith({
        GradingDesktopHeader(uiState = GradingDesktopPreviewData.anna.copy(evaluationName = "Term 1 oral"), onCommand = {}, onBack = {})
    }, width = 1280) {
        onAllNodes(isHeading()).assertCountEquals(1)
        onNodeWithText("Term 1 oral").assert(isHeading())
        onNodeWithText("Grading · Evaluations › Term 1 oral · Class 9b", substring = true).assertIsDisplayed()
        onNodeWithContentDescription("Back to Term 1 oral").assertHasClickAction()
    }

    @Test
    fun `The student's arrow without a name, and when the list is below`() {
        assertStudentArrow("Back to the evaluation", evaluationName = "", target = BackTarget.Evaluation)
        assertStudentArrow("Back to evaluations", evaluationName = "Term 1 oral", target = BackTarget.Evaluations)
    }

    @Test
    fun `The evaluation's arrow says the list, the class or the classes`() {
        assertEvaluationArrow("Back to evaluations", target = null)
        assertEvaluationArrow("Back to evaluations", target = BackTarget.Evaluations)
        assertEvaluationArrow("Back to 9b", target = BackTarget.Class)
        assertEvaluationArrow("Back to the class", target = BackTarget.Class, className = "")
        assertEvaluationArrow("Back to classes", target = BackTarget.Classes)
    }

    private fun assertStudentArrow(description: String, evaluationName: String, target: BackTarget) = runWith({
        CompositionLocalProvider(LocalBackTarget provides target) {
            GradingPhoneHeader(uiState = GradingPreviewData.lena.copy(evaluationName = evaluationName), onCommand = {}, onBack = {})
        }
    }) { onNodeWithContentDescription(description).assertHasClickAction() }

    private fun assertEvaluationArrow(description: String, target: BackTarget?, className: String = "9b") = runWith({
        CompositionLocalProvider(LocalBackTarget provides target) {
            EvaluationHeader(
                uiState = EvaluationPreviewData.evaluation().copy(className = className),
                layout = CriteriaTreeLayout.Phone,
                showsBody = true,
                callbacks = EvaluationCallbacks(),
            )
        }
    }) { onNodeWithContentDescription(description).assertHasClickAction() }

    @Composable
    private fun EditorTitle(uiState: EditRubricUIState) =
        EditingRubricTopBar(uiState = uiState, layout = CriteriaTreeLayout.Phone, onBack = {})

    private fun ComposeUiTest.layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(
            text,
            useUnmergedTree = true,
        ).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun runWith(content: @Composable () -> Unit, width: Int = 320, fontScale: Float = 1f, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = width, height = 640) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { AppTheme { Column { content() } } }
            }
            waitForIdle()
            check()
        }

    private companion object {
        const val LONG_STUDENT_NAME = "Maximilian Alexander von Hohenstein-Liebenfels"
    }
}
