package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.IntSize
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel
import de.felixlf.gradingscale2.features.rubric.evaluations.FakeNewEvaluationUIModel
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

/** "Edit descriptors" on the real editor screen stays on (or off) whatever layout the window goes through. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DescriptorEditingResizeTest {
    private var windowWidth by mutableIntStateOf(TWO_PANE_WIDTH)
    private val windowInfo = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize get() = IntSize(windowWidth, WINDOW_HEIGHT)
    }

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `Editing survives a narrower window and the way back`() = runEditor {
        onNodeWithText(EDIT).performClick()
        onNodeWithText(DONE).assertIsDisplayed()

        resizeTo(WRAPPED_WIDTH)
        scrollToDescriptors()
        onNodeWithText(DONE).assertIsDisplayed()

        resizeTo(TWO_PANE_WIDTH)
        onNodeWithText(DONE).assertIsDisplayed()
    }

    @Test
    fun `Editing survives the phone layout in between`() = runEditor {
        onNodeWithText(EDIT).performClick()

        resizeTo(PHONE_WIDTH)
        onNodeWithText(PHONE_ONLY).assertIsDisplayed()
        onNodeWithText(DONE).assertDoesNotExist()

        resizeTo(TWO_PANE_WIDTH)
        onNodeWithText(DONE).assertIsDisplayed()
    }

    @Test
    fun `Done editing below each other stays done side by side`() = runEditor {
        onNodeWithText(EDIT).performClick()
        resizeTo(WRAPPED_WIDTH)
        scrollToDescriptors()
        onNodeWithText(DONE).performClick()

        resizeTo(TWO_PANE_WIDTH)

        onNodeWithText(EDIT).assertIsDisplayed()
    }

    private fun ComposeUiTest.resizeTo(width: Int) {
        windowWidth = width
        waitForIdle()
    }

    private fun ComposeUiTest.scrollToDescriptors() {
        onNode(hasScrollToKeyAction()).performScrollToKey("descriptors")
        waitForIdle()
    }

    private fun runEditor(block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = TWO_PANE_WIDTH, height = WINDOW_HEIGHT) {
        val koin = koinApplication { modules(module { single { SnackbarHostState() } }) }
        val viewModel = EditRubricViewModel(FakeEditRubricUIModel())
        setContent {
            KoinIsolatedContext(koin) {
                CompositionLocalProvider(LocalWindowInfo provides windowInfo) {
                    AppTheme {
                        EditRubricScreen(
                            rubricId = "oral-exam",
                            onBack = {},
                            onOpenRubric = {},
                            onStartGrading = { _, _ -> },
                            newClassWindow = { _, _ -> },
                            viewModel = viewModel,
                            newEvaluationViewModel = NewEvaluationViewModel(FakeNewEvaluationUIModel()),
                        )
                    }
                }
            }
        }
        waitForIdle()
        block()
        koin.close()
    }

    private class FakeEditRubricUIModel : EditRubricUIModel {
        override val scope = CoroutineScope(Dispatchers.Unconfined)
        override val events = Channel<EditRubricUIEvent>(Channel.BUFFERED)
        override val uiState = MutableStateFlow(EditRubricPreviewData.state())

        override fun sendCommand(command: EditRubricCommand) = Unit
    }

    private companion object {
        const val WINDOW_HEIGHT = 1000

        /** The table has room beside the criteria from 1328 dp. */
        const val TWO_PANE_WIDTH = 1400
        const val WRAPPED_WIDTH = 1100
        const val PHONE_WIDTH = 700
        const val EDIT = "Edit descriptors"
        const val DONE = "Done editing"

        /** The footer button's phone text; desktop says "Use for an evaluation". */
        const val PHONE_ONLY = "Use for evaluation"
    }
}
