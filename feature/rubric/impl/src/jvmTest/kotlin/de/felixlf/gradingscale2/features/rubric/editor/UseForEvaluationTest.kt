package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIEvent
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.features.rubric.evaluations.FakeNewEvaluationUIModel
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationPreviewData
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Use for evaluation" on the real editor screen: off with its reason, and on without any text. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class, InternalComposeUiApi::class)
class UseForEvaluationTest {
    private var model = FakeEditRubricUIModel(EditRubricPreviewData.state())
    private var newEvaluation = FakeNewEvaluationUIModel()
    private val started = mutableListOf<String>()

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `Without valid levels the button is off and says why`() = onBothLayouts(EditRubricPreviewData.withoutLevels()) { button ->
        onNodeWithText(button).assertIsNotEnabled()
        onNodeWithText(NO_LEVELS).assertIsDisplayed()
        onNodeWithText(NO_SCALE).assertDoesNotExist()
    }

    @Test
    fun `Without a scale the button is off and asks for one`() {
        onBothLayouts(EditRubricPreviewData.scaleDeleted(isInUse = false)) { button ->
            onNodeWithText(button).assertIsNotEnabled()
            onNodeWithText(NO_SCALE).assertIsDisplayed()
            onNodeWithText(NO_LEVELS).assertDoesNotExist()
        }
    }

    @Test
    fun `A usable rubric has the button on and no text`() = onBothLayouts(EditRubricPreviewData.state()) { button ->
        onNodeWithText(button).assertIsEnabled()
        onNodeWithText(NO_LEVELS).assertDoesNotExist()
        onNodeWithText(NO_SCALE).assertDoesNotExist()
    }

    @Test
    fun `On the phone an open keyboard hides the reason but not the buttons`() {
        var keyboardHeight by mutableIntStateOf(0)
        val keyboard = object : PlatformWindowInsets {
            override val ime = PlatformInsets(getBottom = { keyboardHeight })
        }
        runEditor(EditRubricPreviewData.withoutLevels(), widthDp = 400, windowInsets = keyboard) {
            onNodeWithText(NO_LEVELS).assertIsDisplayed()

            keyboardHeight = 300
            waitForIdle()
            onNodeWithText(NO_LEVELS).assertDoesNotExist()
            onNodeWithText("Duplicate").assertIsDisplayed()
            onNodeWithText("Use for evaluation").assertIsDisplayed()

            keyboardHeight = 0
            waitForIdle()
            onNodeWithText(NO_LEVELS).assertIsDisplayed()
        }
    }

    @Test
    fun `The form opens over the editor and starts grading with the new evaluation`() = onBothLayouts(EditRubricPreviewData.state()) {
        openForm()
        onNodeWithText("Rubric “Oral exam, year 9”").assertIsDisplayed()

        answerCreated("e1", firstStudentId = "s1")
        onNodeWithText(FORM_TITLE).assertDoesNotExist()
        answerCreated("e2", firstStudentId = null)

        assertEquals(listOf("e1 s1", "e2 null"), started)
    }

    /** "Undo" of the scale would lie under the form. */
    @Test
    fun `The form ends the scale snackbar`() = runEditor(EditRubricPreviewData.state(), widthDp = 400) {
        model.events.trySend(EditRubricUIEvent.ScaleChanged("KMK", "previous", ScaleChangeOutcome.NoDescriptors))
        // The text is resolved outside of the composition, and the snackbar fades in and out.
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isNotEmpty() }

        openForm()

        val opened = mainClock.currentTime
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isEmpty() }
        assertTrue(mainClock.currentTime - opened < 2_000, "it did not just run out after its 10 s")
    }

    @Test
    fun `A closed form leaves the editor as it was and opens empty again`() = onBothLayouts(EditRubricPreviewData.state()) { button ->
        openForm()
        nameField().performTextReplacement("Term 1 oral")
        onNode(hasContentDescription("Close") or hasText("Cancel")).performClick()
        waitForIdle()

        onNodeWithText(FORM_TITLE).assertDoesNotExist()
        onNodeWithText(button).assertIsEnabled()
        assertEquals(emptyList(), started)

        openForm()
        onNodeWithText("Term 1 oral").assertDoesNotExist()
    }

    /** The answer of a second tap may come when the teacher is in New class already. */
    @Test
    fun `A new class comes back to the form and a second event does not close it`() = runEditor(
        EditRubricPreviewData.state(),
        widthDp = 1300,
    ) {
        openForm()
        nameField().performTextReplacement("Term 1 oral")
        onNodeWithContentDescription("Class").performClick()
        waitForIdle()
        onNodeWithText("+ New class…").performClick()
        waitForIdle()
        openForm()

        onNodeWithText("Create 9a").performClick()
        waitForIdle()

        nameField().assertTextContains("Term 1 oral")
        onNodeWithText("Start grading").assertIsEnabled().performClick()
        assertEquals(NewEvaluationCommand.Create("Term 1 oral", "9a", chosenRubricId = null), newEvaluation.commands.last())
    }

    private fun ComposeUiTest.nameField() = onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))

    /** What the UIModel answers after it has saved the rubric. */
    private fun ComposeUiTest.openForm() {
        model.events.trySend(EditRubricUIEvent.OpenNewEvaluation)
        waitForIdle()
    }

    private fun ComposeUiTest.answerCreated(evaluationId: String, firstStudentId: String?) {
        newEvaluation.events.trySend(NewEvaluationUIEvent.Created(evaluationId, firstStudentId))
        waitForIdle()
    }

    private fun onBothLayouts(uiState: EditRubricUIState, check: ComposeUiTest.(button: String) -> Unit) {
        runEditor(uiState, widthDp = 400) { check("Use for evaluation") }
        runEditor(uiState, widthDp = 1300) { check("Use for an evaluation") }
    }

    private fun runEditor(
        uiState: EditRubricUIState,
        widthDp: Int,
        windowInsets: PlatformWindowInsets = object : PlatformWindowInsets {},
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = widthDp, height = 1000) {
        val koin = koinApplication { modules(module { single { SnackbarHostState() } }) }
        model = FakeEditRubricUIModel(uiState)
        newEvaluation = FakeNewEvaluationUIModel(NewEvaluationPreviewData.fixedRubric())
        started.clear()
        val viewModel = EditRubricViewModel(model)
        val newEvaluationViewModel = NewEvaluationViewModel(newEvaluation)
        setContent {
            KoinIsolatedContext(koin) {
                CompositionLocalProvider(LocalPlatformWindowInsets provides windowInsets) {
                    AppTheme {
                        EditRubricScreen(
                            rubricId = "oral-exam",
                            onBack = {},
                            onOpenRubric = {},
                            onStartGrading = { evaluationId, studentId -> started += "$evaluationId $studentId" },
                            newClassWindow = { onCreated, _ -> TextButton(onClick = { onCreated("9a") }) { Text("Create 9a") } },
                            viewModel = viewModel,
                            newEvaluationViewModel = newEvaluationViewModel,
                        )
                    }
                }
            }
        }
        waitForIdle()
        block()
        koin.close()
    }

    private class FakeEditRubricUIModel(state: EditRubricUIState) : EditRubricUIModel {
        override val scope = CoroutineScope(Dispatchers.Unconfined)
        override val events = Channel<EditRubricUIEvent>(Channel.BUFFERED)
        override val uiState = MutableStateFlow(state)

        override fun sendCommand(command: EditRubricCommand) = Unit
    }

    private companion object {
        const val FORM_TITLE = "New evaluation"
        const val NO_LEVELS = "This rubric has no valid levels, so it cannot be used for an evaluation."
        const val NO_SCALE = "Choose a grading scale first."
    }
}
