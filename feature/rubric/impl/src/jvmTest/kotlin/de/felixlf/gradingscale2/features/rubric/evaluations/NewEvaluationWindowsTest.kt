package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIModel
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The "New evaluation" windows as any screen can host them, with a fixed and with a free rubric. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class NewEvaluationWindowsTest {
    private val model = FakeNewEvaluationUIModel()
    private var overlay by mutableStateOf<NewEvaluationOverlay?>(NewEvaluationOverlay.Form)
    private val opened = mutableListOf<String>()

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `For one rubric the form names it and asks only for the class`() = onBothLayouts(rubricId = "r1") {
        onNodeWithText("Rubric “Oral exam, year 9”").assertIsDisplayed()
        onNodeWithContentDescription("Rubric").assertDoesNotExist()
        onNodeWithText("Start grading").assertIsNotEnabled()

        chooseClass()
        onNodeWithText("Start grading").assertIsEnabled().performClick()

        assertEquals(listOf(NewEvaluationCommand.Load("r1"), NewEvaluationCommand.Create("", "9b", null)), model.commands)
    }

    @Test
    fun `Without a given rubric nothing starts before one is chosen`() = onBothLayouts(rubricId = null) {
        onNodeWithText("Rubric “", substring = true).assertDoesNotExist()
        chooseClass()
        onNodeWithText("Start grading").assertIsNotEnabled()

        onNodeWithContentDescription("Rubric").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Oral exam · French").performClick()
        waitForIdle()

        onNodeWithContentDescription("Rubric").assertTextContains("Oral exam · French")
        onNodeWithText("Start grading").assertIsEnabled().performClick()
        assertEquals(listOf(NewEvaluationCommand.Load(null), NewEvaluationCommand.Create("", "9b", "r2")), model.commands)
    }

    @Test
    fun `A chosen rubric that is deleted is no choice any more`() = runWindows(rubricId = null, AdaptiveLayout.Phone) {
        chooseClass()
        onNodeWithContentDescription("Rubric").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Oral exam · French").performClick()
        waitForIdle()

        model.uiState.value = NewEvaluationPreviewData.freeRubric(persistentListOf())
        waitForIdle()

        onNodeWithText("Start grading").assertIsNotEnabled()
        onNodeWithText("No saved rubrics yet. Create one under Rubrics first.").assertExists()
    }

    @Test
    fun `Name and rubric are still there after a new class`() = runWindows(rubricId = null, AdaptiveLayout.Desktop) {
        onNode(hasSetTextAction() and hasText("")).performTextReplacement("Term 1 oral")
        onNodeWithContentDescription("Rubric").performClick()
        waitForIdle()
        onNodeWithText("Oral exam · French").performClick()
        waitForIdle()
        onNodeWithContentDescription("Class").performClick()
        waitForIdle()
        onNodeWithText("+ New class…").performClick()
        waitForIdle()
        onNodeWithText("Create 9a").performClick()
        waitForIdle()

        onNodeWithText("Start grading").assertIsEnabled().performClick()
        assertEquals(NewEvaluationCommand.Create("Term 1 oral", "9a", "r2"), model.commands.last())
    }

    @Test
    fun `A created evaluation closes the form and opens the first student or the evaluation`() = runWindows("r1", AdaptiveLayout.Phone) {
        model.events.trySend(NewEvaluationUIEvent.Created("e1", "9b", firstStudentId = "s1"))
        waitForIdle()
        assertEquals(null, overlay)

        model.events.trySend(NewEvaluationUIEvent.Created("e2", "9a", firstStudentId = null))
        waitForIdle()
        assertEquals(listOf("created for 9b", "grade e1 s1", "created for 9a", "open e2"), opened)
    }

    private fun ComposeUiTest.chooseClass() {
        if (overlayLayout == AdaptiveLayout.Desktop) {
            onNodeWithContentDescription("Class").performClick()
            waitForIdle()
            onNodeWithText("9b · 6 students").performClick()
        } else {
            onNodeWithText("9b").performScrollTo().performClick()
        }
        waitForIdle()
    }

    private var overlayLayout = AdaptiveLayout.Phone

    private fun onBothLayouts(rubricId: String?, block: ComposeUiTest.() -> Unit) = AdaptiveLayout.entries.forEach { layout ->
        model.commands.clear()
        overlay = NewEvaluationOverlay.Form
        runWindows(rubricId, layout, block)
    }

    private fun runWindows(rubricId: String?, layout: AdaptiveLayout, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Phone) 400 else 1000, height = 900) {
            overlayLayout = layout
            model.uiState.value = if (rubricId == null) NewEvaluationPreviewData.freeRubric() else NewEvaluationPreviewData.fixedRubric()
            val viewModel = NewEvaluationViewModel(model)
            setContent {
                AppTheme {
                    NewEvaluationWindows(
                        rubricId = rubricId,
                        overlay = overlay,
                        layout = layout,
                        onOverlayChange = { overlay = it },
                        onCreated = { classId -> opened += "created for $classId" },
                        onOpenEvaluation = { opened += "open $it" },
                        onStartGrading = { evaluationId, studentId -> opened += "grade $evaluationId $studentId" },
                        newClassWindow = { onCreated, _ -> TextButton(onClick = { onCreated("9a") }) { Text("Create 9a") } },
                        viewModel = viewModel,
                    )
                }
            }
            waitForIdle()
            block()
        }

    private class FakeNewEvaluationUIModel : NewEvaluationUIModel {
        override val scope = CoroutineScope(Dispatchers.Unconfined)
        override val events = Channel<NewEvaluationUIEvent>(Channel.BUFFERED)
        override val uiState = MutableStateFlow(NewEvaluationUIState.Loading)
        val commands = mutableListOf<NewEvaluationCommand>()

        override fun sendCommand(command: NewEvaluationCommand) {
            commands += command
        }
    }
}
