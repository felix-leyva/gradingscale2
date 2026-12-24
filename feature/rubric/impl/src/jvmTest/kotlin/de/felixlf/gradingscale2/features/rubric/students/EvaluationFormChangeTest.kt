package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.grading.GradingTestWindow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

/** Turning the phone moves the details of the evaluation into the list, which must not lose its place (issue #68). */
@OptIn(ExperimentalTestApi::class)
class EvaluationFormChangeTest {
    private var window by mutableStateOf(UPRIGHT)
    private val windowInfo = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize get() = IntSize(window.windowWidth, window.windowHeight)
    }

    private val uiState = EvaluationPreviewData.evaluation(
        name = "Term 1 oral",
        students = (1..STUDENT_COUNT).map { number ->
            EvaluationPreviewData.students[1].copy(studentId = "s$number", name = "Student $number")
        }.toImmutableList(),
    )

    @Test
    fun `At the top the details appear after turning and go again`() = runPage(start = UPRIGHT) {
        switchTo(SIDEWAYS)
        onNode(hasText("Term 1 oral") and !isHeading()).assertIsDisplayed()
        onNodeWithText(DETAILS).assertIsDisplayed()

        switchTo(UPRIGHT)
        onNode(hasText("Term 1 oral") and !isHeading()).assertDoesNotExist()
        onNodeWithText("Students of 9b").assertIsDisplayed()

        switchTo(SIDEWAYS)
        onNodeWithText(DETAILS).assertIsDisplayed()
    }

    @Test
    fun `A scrolled list keeps its student in both directions`() = listOf(UPRIGHT to SIDEWAYS, SIDEWAYS to UPRIGHT).forEach { (from, to) ->
        runPage(start = from) {
            onNode(hasScrollAction()).performScrollToIndex(ITEMS_BEFORE_STUDENTS + 5)
            waitForIdle()
            assertEquals("Student 6", topStudent())
            switchTo(to)
            assertEquals("Student 6", topStudent())
            switchTo(from)
            assertEquals("Student 6", topStudent())
        }
    }

    private fun runPage(start: GradingTestWindow, check: ComposeUiTest.() -> Unit) {
        window = start
        runDesktopComposeUiTest(width = 640, height = 640) {
            setContent {
                CompositionLocalProvider(LocalWindowInfo provides windowInfo, LocalDensity provides Density(1f)) {
                    AppTheme {
                        Box(Modifier.size(window.contentWidth.dp, window.contentHeight.dp)) {
                            EvaluationContent(
                                uiState = uiState,
                                layout = CriteriaTreeLayout.Phone,
                                callbacks = EvaluationCallbacks(),
                                snackbarHostState = remember { SnackbarHostState() },
                            )
                        }
                    }
                }
            }
            waitForIdle()
            check()
        }
    }

    private fun ComposeUiTest.switchTo(target: GradingTestWindow) {
        window = target
        waitForIdle()
    }

    /** The first student who is not above the list's top edge. */
    private fun ComposeUiTest.topStudent(): String {
        val listTop = onNode(hasScrollAction()).getUnclippedBoundsInRoot().top.value
        return (1..STUDENT_COUNT).map { "Student $it" }.first { name ->
            onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes().any { it.positionInRoot.y >= listTop }
        }
    }

    private companion object {
        const val STUDENT_COUNT = 28

        /** The details and "Students of 9b". */
        const val ITEMS_BEFORE_STUDENTS = 2
        const val DETAILS = "Class 9b · Oral exam, year 9 · 0 of 28 students done"
        val UPRIGHT = GradingTestWindow.UprightWider
        val SIDEWAYS = GradingTestWindow.SidewaysThreeButtons
    }
}
