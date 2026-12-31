package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "⋮" and "Delete rubric" on the real editor screen (#399): the question, or why the rubric cannot be deleted yet. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeleteRubricTest {
    private var model = FakeEditRubricUIModel(usedBy(0))
    private val deletions get() = model.commands.count { it == EditRubricCommand.DeleteRubric }
    private var backs = 0

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `Without evaluations it asks, and only the answer deletes`() = onBothLayouts(usedBy(0)) {
        openWindow()
        onNodeWithText(QUESTION).assertIsDisplayed()
        onNodeWithText("The rubric is deleted with all its criteria and descriptors. This cannot be undone.").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        onNodeWithText(QUESTION).assertDoesNotExist()
        assertEquals(0, deletions)

        openWindow()
        // The menu has closed, or there would be two.
        onNodeWithText("Delete rubric").performClick()
        waitForIdle()
        assertEquals(1, deletions)
        onNodeWithText(QUESTION).assertIsDisplayed()

        model.events.trySend(EditRubricUIEvent.Closed)
        waitForIdle()
        onNodeWithText(QUESTION).assertDoesNotExist()
        assertEquals(1, backs)
    }

    @Test
    fun `With evaluations it says how many and offers no deletion`() {
        mapOf(
            1 to "1 evaluation uses this rubric. Delete it first in Evaluations, then the rubric.",
            2 to "2 evaluations use this rubric. Delete them first in Evaluations, then the rubric.",
        ).forEach { (count, text) ->
            onBothLayouts(usedBy(count)) {
                openWindow()
                onNodeWithText(INFORMATION).assertIsDisplayed()
                onNodeWithText(text).assertIsDisplayed()
                onNodeWithText("Not in the list? Evaluations of archived classes are under “Archived”.").assertIsDisplayed()
                onNodeWithText("Delete rubric").assertDoesNotExist()
                onNodeWithText("Cancel").assertDoesNotExist()

                onNodeWithText("Close").performClick()
                waitForIdle()
                onNodeWithText(INFORMATION).assertDoesNotExist()
                assertEquals(0, deletions)
            }
        }
    }

    @Test
    fun `An evaluation that arrives or goes changes the open window`() = onBothLayouts(usedBy(0)) {
        openWindow()
        showUsage(1)
        onNodeWithText(INFORMATION).assertIsDisplayed()
        onNodeWithText(QUESTION).assertDoesNotExist()

        showUsage(0)
        onNodeWithText(QUESTION).assertIsDisplayed()
        onNodeWithText(INFORMATION).assertDoesNotExist()
    }

    @Test
    fun `A refusal counts more than an older number on the screen`() = onBothLayouts(usedBy(0)) {
        openWindow()
        model.events.trySend(EditRubricUIEvent.RubricDeletionRefused(evaluationCount = 2))
        waitForIdle()
        onNodeWithText("2 evaluations use this rubric.", substring = true).assertIsDisplayed()

        showUsage(1)
        onNodeWithText("2 evaluations use this rubric.", substring = true).assertIsDisplayed()
        showUsage(3)
        onNodeWithText("3 evaluations use this rubric.", substring = true).assertIsDisplayed()

        onNodeWithText("Close").performClick()
        waitForIdle()
        showUsage(0)
        openWindow()
        onNodeWithText(QUESTION).assertIsDisplayed()
    }

    @Test
    fun `While something runs neither the menu nor the answer can be tapped`() = onBothLayouts(usedBy(0)) {
        onNodeWithContentDescription(MORE).assertIsEnabled()
        openWindow()
        model.uiState.update { it.copy(isBusy = true) }
        waitForIdle()

        onNodeWithText("Delete rubric").assertIsNotEnabled()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        onNodeWithText(QUESTION).assertDoesNotExist()
        onNodeWithContentDescription(MORE).assertIsNotEnabled()
    }

    @Test
    fun `A failed deletion closes the window, but no other one`() = runEditor(usedBy(0), widthDp = 400) {
        openWindow()
        model.events.trySend(EditRubricUIEvent.RubricDeletionFailed)
        waitForIdle()
        onNodeWithText(QUESTION).assertDoesNotExist()
        assertEquals(0, backs)

        onNodeWithText(LevelsPreviewData.grundschule.gradeScaleName).performClick()
        waitForIdle()
        onNodeWithText(LevelsPreviewData.kmk.gradeScaleName).assertIsDisplayed()
        model.events.trySend(EditRubricUIEvent.RubricDeletionFailed)
        waitForIdle()
        onNodeWithText(LevelsPreviewData.kmk.gradeScaleName).assertIsDisplayed()
    }

    @Test
    fun `A rubric without a name is called so in both windows`() = onBothLayouts(usedBy(0).copy(name = "  ")) {
        openWindow()
        onNodeWithText("Delete “Name missing”?").assertIsDisplayed()
        showUsage(1)
        onNodeWithText("“Name missing” can't be deleted yet").assertIsDisplayed()
    }

    @Test
    fun `With the largest text on a small phone the button can be scrolled to`() = runDesktopComposeUiTest(width = 320, height = 568) {
        model = FakeEditRubricUIModel(usedBy(3))
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) { DeleteRubricTestScreen(model) }
        }
        waitForIdle()
        openWindow()
        onNodeWithText("Close").performScrollTo().assertIsDisplayed().performClick()
        waitForIdle()
        onNodeWithText(INFORMATION).assertDoesNotExist()
    }

    @Test
    fun `There is no menu while the rubric is loaded or missing`() {
        listOf(EditRubricUIState(isLoading = true, isMissing = false, rubricId = ""), EditRubricPreviewData.missing).forEach { state ->
            onBothLayouts(state) { onNodeWithContentDescription(MORE).assertDoesNotExist() }
        }
    }

    @Test
    fun `The menu is there with and without sharing`() = listOf<(@Composable (String, () -> Unit) -> Unit)?>(null, { _, _ -> }).forEach {
        onBothLayouts(usedBy(0), shareWindow = it) {
            openWindow()
            onNodeWithText(QUESTION).assertIsDisplayed()
        }
    }

    /** "Undo" of the scale would lie under the window. */
    @Test
    fun `The window ends the scale snackbar`() = runEditor(usedBy(0), widthDp = 400) {
        model.events.trySend(EditRubricUIEvent.ScaleChanged("KMK", "previous", ScaleChangeOutcome.NoDescriptors))
        // The text is resolved outside of the composition, and the snackbar fades in and out.
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isNotEmpty() }

        openWindow()

        val opened = mainClock.currentTime
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isEmpty() }
        assertTrue(mainClock.currentTime - opened < 2_000, "it did not just run out after its 10 s")
    }

    private fun ComposeUiTest.openWindow() {
        openMoreMenu()
        tapDeleteRubric()
    }

    private fun ComposeUiTest.showUsage(evaluationCount: Int) {
        model.uiState.update { it.copy(usage = usage(evaluationCount)) }
        waitForIdle()
    }

    private fun onBothLayouts(
        uiState: EditRubricUIState,
        shareWindow: (@Composable (String, () -> Unit) -> Unit)? = null,
        check: ComposeUiTest.() -> Unit,
    ) = listOf(400, 1300).forEach { runEditor(uiState, widthDp = it, shareWindow, check) }

    private fun runEditor(
        uiState: EditRubricUIState,
        widthDp: Int,
        shareWindow: (@Composable (String, () -> Unit) -> Unit)? = null,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = widthDp, height = 1000) {
        model = FakeEditRubricUIModel(uiState)
        backs = 0
        setContent { DeleteRubricTestScreen(model, onBack = { backs++ }, shareWindow = shareWindow) }
        waitForIdle()
        block()
    }

    private companion object {
        const val MORE = "More options"
        const val QUESTION = "Delete “Oral exam, year 9”?"
        const val INFORMATION = "“Oral exam, year 9” can't be deleted yet"

        fun usage(evaluationCount: Int) =
            RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = evaluationCount)

        fun usedBy(evaluationCount: Int): EditRubricUIState = EditRubricPreviewData.state().copy(usage = usage(evaluationCount))
    }
}
