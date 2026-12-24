package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.features.rubric.evaluations.FakeNewEvaluationUIModel
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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

/** The whole way through the real editor screen: tree, question, snackbar and Undo. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SplitGradedCriterionTest {
    private val uiModel = FakeEditRubricUIModel()
    private val before = uiModel.uiState.value.criteria
    private val execution: Criterion get() = uiModel.uiState.value.criteria.last()

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `Desktop asks before the first sub-criterion`() = asksAndCancels(widthDp = DESKTOP_WIDTH)

    @Test
    fun `Phone asks before the first sub-criterion`() = asksAndCancels(widthDp = PHONE_WIDTH)

    @Test
    fun `Undo after a confirmed split brings the criteria back`() = runEditor(DESKTOP_WIDTH) {
        addSubToExecution()
        onNodeWithText(CONFIRM).performClick()
        waitUntilExactlyOneExists(hasText(SNACKBAR))
        assertEquals(1, execution.subCriteria.size)

        onNodeWithText("Undo").performClick()
        waitForIdle()

        assertEquals(before, uiModel.uiState.value.criteria)
    }

    /** Known limit of the snackbar, as after a delete: the next edit of the tree ends Undo. */
    @Test
    fun `Naming the new sub-criterion ends Undo and keeps the name`() = runEditor(DESKTOP_WIDTH) {
        addSubToExecution()
        onNodeWithText(CONFIRM).performClick()
        waitUntilExactlyOneExists(hasText(SNACKBAR))

        onNode(hasSetTextAction() and hasText(execution.subCriteria.single().name)).performScrollTo().performTextReplacement("Timing")
        waitForIdle()

        onNodeWithText(SNACKBAR).assertDoesNotExist()
        assertEquals(listOf("Timing"), execution.subCriteria.map { it.name })
    }

    @Test
    fun `A main criterion with sub-criteria gets another one at once`() = addsAtOnce(mainName = "Grammar")

    @Test
    fun `A criterion without grades gets its first sub-criterion at once`() {
        val noGrades = CriterionGradeCount(gradeCount = 0, studentCount = 0, evaluationCount = 0)
        uiModel.uiState.update { it.copy(deleteImpacts = persistentMapOf(execution.id to noGrades)) }

        addsAtOnce(mainName = "Execution")
    }

    private fun addsAtOnce(mainName: String) = runEditor(DESKTOP_WIDTH) {
        val subCountBefore = subCountOf(mainName)

        addSubTo(mainName)

        onNodeWithText(CONFIRM).assertDoesNotExist()
        assertEquals(subCountBefore + 1, subCountOf(mainName))
        onNodeWithText("Undo").assertDoesNotExist()
    }

    private fun subCountOf(mainName: String): Int = uiModel.uiState.value.criteria.single { it.name == mainName }.subCriteria.size

    private fun asksAndCancels(widthDp: Int) = runEditor(widthDp) {
        addSubToExecution()

        onNodeWithText("Add a sub-criterion to “Execution”?").assertIsDisplayed()
        assertEquals(before, uiModel.uiState.value.criteria)

        onNodeWithText("Cancel").performClick()
        waitForIdle()

        onNodeWithText(CONFIRM).assertDoesNotExist()
        assertEquals(before, uiModel.uiState.value.criteria)
    }

    private fun ComposeUiTest.addSubToExecution() = addSubTo("Execution")

    private fun ComposeUiTest.addSubTo(mainName: String) {
        onNodeWithContentDescription("Add sub-criterion to $mainName").performScrollTo().performClick()
        waitForIdle()
    }

    private fun runEditor(widthDp: Int, block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = widthDp, height = 1000) {
        val koin = koinApplication { modules(module { single { SnackbarHostState() } }) }
        setContent {
            KoinIsolatedContext(koin) {
                AppTheme {
                    EditRubricScreen(
                        rubricId = "oral-exam",
                        onBack = {},
                        onOpenRubric = {},
                        onStartGrading = { _, _ -> },
                        newClassWindow = { _, _ -> },
                        viewModel = EditRubricViewModel(uiModel),
                        newEvaluationViewModel = NewEvaluationViewModel(FakeNewEvaluationUIModel()),
                    )
                }
            }
        }
        waitForIdle()
        block()
        koin.close()
    }

    /** Keeps the criteria like the real UIModel does, without saving. */
    private class FakeEditRubricUIModel : EditRubricUIModel {
        override val scope = CoroutineScope(Dispatchers.Unconfined)
        override val events = Channel<EditRubricUIEvent>(Channel.BUFFERED)
        override val uiState = MutableStateFlow<EditRubricUIState>(
            EditRubricPreviewData.state(isInUse = true).let { state ->
                state.copy(deleteImpacts = persistentMapOf(state.criteria.last().id to EditRubricPreviewData.executionImpact))
            },
        )

        override fun sendCommand(command: EditRubricCommand) {
            if (command is EditRubricCommand.UpdateCriteria) uiState.update { it.copy(criteria = command.criteria) }
        }
    }

    private companion object {
        const val DESKTOP_WIDTH = 1300
        const val PHONE_WIDTH = 400
        const val CONFIRM = "Delete and recalculate"
        const val SNACKBAR = "Grades for “Execution” deleted"
    }
}
