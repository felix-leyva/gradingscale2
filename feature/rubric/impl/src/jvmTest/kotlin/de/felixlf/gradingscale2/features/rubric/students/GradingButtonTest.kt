package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test

/** The button of the evaluation page says with whom it goes on, or is not there. */
@OptIn(ExperimentalTestApi::class)
class GradingButtonTest {
    @Test
    fun `A started evaluation continues with the next student`() = onBothLayouts(EvaluationPreviewData.evaluation()) {
        onNodeWithText("Continue with Emre Yilmaz").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `An evaluation without grades starts`() = onBothLayouts(
        EvaluationPreviewData.evaluation(
            students = EvaluationPreviewData.students.map { it.copy(status = StudentGradingStatus.NotStarted) }.toImmutableList(),
        ),
    ) { onNodeWithText("Start grading").assertIsDisplayed().assertIsEnabled() }

    @Test
    fun `Without students the button is off`() =
        onBothLayouts(
            EvaluationPreviewData.evaluation(students = persistentListOf()),
        ) { onNodeWithText("Start grading").assertIsNotEnabled() }

    @Test
    fun `Nothing to continue when all are done`() = onBothLayouts(EvaluationPreviewData.allDone) { assertNoButton() }

    @Test
    fun `Without a scale the page says why there is no button`() = onBothLayouts(EvaluationPreviewData.unavailable) {
        assertNoButton()
        onNodeWithText("The rubric or grading scale of this evaluation is no longer available.", substring = true).assertIsDisplayed()
        onNodeWithText("Open the rubric to see what you can do.", substring = true).assertIsDisplayed()
    }

    private fun ComposeUiTest.assertNoButton() {
        onNodeWithText("Start grading").assertDoesNotExist()
        onNodeWithText("Continue with", substring = true).assertDoesNotExist()
    }

    private fun onBothLayouts(uiState: EvaluationUIState, check: ComposeUiTest.() -> Unit) = AdaptiveLayout.entries.forEach { layout ->
        runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Phone) 400 else 1000, height = 800) {
            setContent {
                AppTheme {
                    EvaluationContent(
                        uiState = uiState,
                        layout = layout,
                        callbacks = EvaluationCallbacks(),
                        snackbarHostState = remember { SnackbarHostState() },
                    )
                }
            }
            waitForIdle()
            check()
        }
    }
}
