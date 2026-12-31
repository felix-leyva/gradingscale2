package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the compact header and result bar leave out must still be there, for the eye and for a screen reader. */
@OptIn(ExperimentalTestApi::class)
class GradingCompactHeaderTest {
    private val commands = mutableListOf<GradeStudentCommand>()
    private var backCount = 0
    private val longName = GradingPreviewData.lena.copy(studentName = LONG_NAME)

    @Test
    fun `A cut name is whole for a screen reader and in the list`() = runScreen(longName) {
        assertTrue(headerName(LONG_NAME).layout().hasVisualOverflow)
        assertFalse(listText(LONG_NAME).assertIsDisplayed().layout().hasVisualOverflow)
        listText("Grading · Spanish oral exam · 9b · 4 of 6").assertExists()
        listText("3 of 6 graded · saved").assertExists()
    }

    @Test
    fun `A usual long name fits on two lines`() = runScreen(GradingPreviewData.lena.copy(studentName = "Christopher Weissmann")) {
        val layout = headerName("Christopher Weissmann").layout()
        assertFalse(layout.hasVisualOverflow)
        assertEquals(2, layout.lineCount)
    }

    @Test
    fun `A name that the header shows whole is not repeated in the list`() =
        listOf("Lena Hoffmann", "Christopher Weissmann").forEach { name ->
            runScreen(GradingPreviewData.lena.copy(studentName = name)) {
                headerName(name).assertIsDisplayed()
                listText(name).assertDoesNotExist()
                listText("Grading · Spanish oral exam · 9b · 4 of 6").assertExists()
            }
        }

    @Test
    fun `The list follows the header from a cut name to a whole one and back`() {
        var uiState by mutableStateOf(longName)
        runDesktopComposeUiTest(width = 320, height = 640) {
            setContent { GradingTestWindow.Upright.Screen(uiState = uiState, fontScale = 2f) }
            listText(LONG_NAME).assertExists()

            uiState = GradingPreviewData.lena
            waitForIdle()
            listText("Lena Hoffmann").assertDoesNotExist()

            uiState = longName
            waitForIdle()
            listText(LONG_NAME).assertExists()
        }
    }

    @Test
    fun `Back, the student menu, Previous, Next and the calculation still work`() = runScreen(longName) {
        onNodeWithContentDescription("Back to Spanish oral exam").performClick()
        headerName(LONG_NAME).performClick()
        onNodeWithContentDescription("Previous student").performClick()
        onNodeWithContentDescription("Next student").performClick()
        resultBar("PROVISIONAL").performClick()

        assertEquals(1, backCount)
        assertEquals(
            listOf(
                GradeStudentCommand.OpenStudentSheet,
                GradeStudentCommand.PreviousStudent,
                GradeStudentCommand.NextStudent,
                GradeStudentCommand.OpenCalculationSheet,
            ),
            commands,
        )
    }

    @Test
    fun `The result bar says what a tap does without showing it`() = runScreen(longName) {
        onNodeWithText("See calculation").assertDoesNotExist()
        assertEquals("See calculation", resultBar("PROVISIONAL").clickLabel())
    }

    @Test
    fun `The result bar is read in the order it is seen`() {
        listOf(GradingTestWindow.Upright, GradingTestWindow.SidewaysThreeButtons).forEach { window ->
            runScreen(GradingPreviewData.anna, window = window) {
                val spoken = resultBar("FINAL RESULT").fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
                assertEquals(listOf("FINAL RESULT", "87.7%", "2"), spoken)
            }
        }
    }

    @Test
    fun `Not saved replaces the first text of the result`() {
        runScreen(GradingPreviewData.anna) { resultBar("FINAL RESULT").assertIsDisplayed() }
        runScreen(GradingPreviewData.anna.copy(saveStatus = GradingSaveStatus.Failed)) {
            resultBar("Not saved").assertIsDisplayed()
            onNodeWithText("FINAL RESULT").assertDoesNotExist()
        }
    }

    @Test
    fun `The longest grade of the shipped scales is never cut`() {
        val widestResult = GradingPreviewData.anna.result?.copy(percentText = "88.88", gradeBadgeText = "G2+")
        val cut = GradingTestWindow.entries.flatMap { window ->
            listOf(1f, 1.3f, 1.5f, 2f).mapNotNull { fontScale ->
                var cutTexts = emptyList<String>()
                runScreen(GradingPreviewData.anna.copy(result = widestResult), fontScale, window) {
                    cutTexts = listOf("FINAL RESULT", "88.88%", "G2+").filter { isCut(it) }
                }
                cutTexts.takeIf { it.isNotEmpty() }?.let { "$window at $fontScale: $it" }
            }
        }
        assertEquals(emptyList(), cut)
    }

    @Test
    fun `An own long grade name does not take a second line on a phone on its side`() {
        val longGrade = GradingPreviewData.anna.result?.copy(percentText = "88.88", gradeBadgeText = "Outstanding-with-distinction")
        listOf(GradingTestWindow.SidewaysGestures, GradingTestWindow.SidewaysThreeButtons).forEach { window ->
            runScreen(GradingPreviewData.anna.copy(result = longGrade), window = window) {
                val label = onNodeWithText("FINAL RESULT", useUnmergedTree = true).getUnclippedBoundsInRoot()
                val percent = onNodeWithText("88.88%", useUnmergedTree = true).getUnclippedBoundsInRoot()
                assertTrue(percent.top < label.bottom, "Two lines in $window")
            }
        }
    }

    @Test
    fun `The compact form starts at 130 percent text`() {
        runScreen(longName, fontScale = 1.29f) { assertFalse(isCompact()) }
        listOf(1.3f, 1.49f, 1.5f).forEach { fontScale -> runScreen(longName, fontScale = fontScale) { assertTrue(isCompact()) } }
    }

    @Test
    fun `A window lower than 480 dp is compact at normal text`() {
        runScreen(longName, fontScale = 1f, windowHeight = 480) { assertFalse(isCompact()) }
        runScreen(longName, fontScale = 1f, windowHeight = 479) { assertTrue(isCompact()) }
    }

    @Test
    fun `Next still works when the student is gone`() = runScreen(GradingPreviewData.studentMissing) {
        onNodeWithText("This student is no longer in this evaluation.").assertExists()
        onNodeWithContentDescription("Next student").performClick()
        assertEquals(listOf<GradeStudentCommand>(GradeStudentCommand.NextStudent), commands)
    }

    @Test
    fun `A deleted evaluation shows only its message`() = runScreen(GradeStudentUIState(isLoading = false, isMissing = true)) {
        onNodeWithText("This evaluation no longer exists.").assertIsDisplayed()
        onNodeWithContentDescription("Next student").assertDoesNotExist()
    }

    private fun runScreen(
        uiState: GradeStudentUIState,
        fontScale: Float = 2f,
        window: GradingTestWindow = GradingTestWindow.Upright,
        windowHeight: Int = window.windowHeight,
        check: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = window.windowWidth, height = windowHeight) {
        setContent {
            window.Screen(uiState = uiState, fontScale = fontScale, onBack = { backCount++ }, onCommand = { commands += it })
        }
        waitForIdle()
        check()
    }

    private fun ComposeUiTest.isCompact(): Boolean =
        onAllNodes(hasText("See calculation"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()

    private fun ComposeUiTest.headerName(name: String) =
        onNode(hasText(name) and !hasAnyAncestor(hasScrollAction()), useUnmergedTree = true)

    private fun ComposeUiTest.listText(text: String) = onNode(hasText(text) and hasAnyAncestor(hasScrollAction()), useUnmergedTree = true)

    private fun ComposeUiTest.resultBar(label: String) = onNode(hasText(label) and hasClickAction())

    /** Also cut when the text keeps its width but lies under the next one or outside the bar. */
    private fun ComposeUiTest.isCut(text: String): Boolean {
        val node = onNodeWithText(text, useUnmergedTree = true)
        val layout = node.layout()
        val bounds = node.getUnclippedBoundsInRoot()
        val rightEdge = onRoot().getUnclippedBoundsInRoot().right
        return layout.size.width < floor(layout.multiParagraph.maxIntrinsicWidth) || bounds.right > rightEdge
    }

    private fun SemanticsNodeInteraction.clickLabel(): String? = fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private companion object {
        const val LONG_NAME = "Maximilian Alexander von Hohenstein-Liebenfels"
    }
}
