package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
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
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class, InternalComposeUiApi::class)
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
        val viewModel = EditRubricViewModel(FakeEditRubricUIModel(uiState))
        setContent {
            KoinIsolatedContext(koin) {
                CompositionLocalProvider(LocalPlatformWindowInsets provides windowInsets) {
                    AppTheme {
                        EditRubricScreen(
                            rubricId = "oral-exam",
                            onBack = {},
                            onOpenRubric = {},
                            onUseForEvaluation = {},
                            viewModel = viewModel,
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
        const val NO_LEVELS = "This rubric has no valid levels, so it cannot be used for an evaluation."
        const val NO_SCALE = "Choose a grading scale first."
    }
}
