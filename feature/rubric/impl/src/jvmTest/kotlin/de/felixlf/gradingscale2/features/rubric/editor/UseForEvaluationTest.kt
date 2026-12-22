package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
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

/** "Use for evaluation" on the real editor screen: off with its reason, and on without any text. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class UseForEvaluationTest {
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

    private fun onBothLayouts(uiState: EditRubricUIState, check: ComposeUiTest.(button: String) -> Unit) {
        runEditor(uiState, widthDp = 400) { check("Use for evaluation") }
        runEditor(uiState, widthDp = 1300) { check("Use for an evaluation") }
    }

    private fun runEditor(uiState: EditRubricUIState, widthDp: Int, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = widthDp, height = 1000) {
            val koin = koinApplication { modules(module { single { SnackbarHostState() } }) }
            setContent {
                KoinIsolatedContext(koin) {
                    AppTheme {
                        EditRubricScreen(
                            rubricId = "oral-exam",
                            onBack = {},
                            onOpenRubric = {},
                            onUseForEvaluation = {},
                            viewModel = EditRubricViewModel(FakeEditRubricUIModel(uiState)),
                        )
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
        const val NO_LEVELS = "This rubric has no valid levels, so it cannot be used for an evaluation."
        const val NO_SCALE = "Choose a grading scale first."
    }
}
