package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.grading.GradingTestWindow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What title and button leave for the students on the smallest phones (issue #68). Never lower a minimum. */
@OptIn(ExperimentalTestApi::class)
class EvaluationViewportTest {
    @Test
    fun `Upright at 130, 149 and 200 percent text`() = listOf(1.3f, 1.49f, 2f).forEach { fontScale ->
        assertRoom(GradingTestWindow.Upright, fontScale, minRoom = 240.dp)
    }

    @Test
    fun `On its side at 200 percent text`() =
        listOf(GradingTestWindow.SidewaysGestures, GradingTestWindow.SidewaysThreeButtons).forEach { window ->
            assertRoom(window, fontScale = 2f, minRoom = 160.dp)
        }

    /** The usual case: nobody has to scroll to see who is there. */
    @Test
    fun `With usual names one student and the start of the next are in view`() = listOf(
        GradingTestWindow.Upright to 1.3f,
        GradingTestWindow.Upright to 1.49f,
        GradingTestWindow.SidewaysGestures to 1f,
        GradingTestWindow.SidewaysThreeButtons to 1f,
    ).forEach { (window, fontScale) ->
        runPage(window, fontScale, EvaluationPreviewData.evaluation(name = "Term 1 oral")) {
            val list = listBounds()
            val first = onNode(hasText("Anna Becker") and hasClickAction()).getUnclippedBoundsInRoot()
            val second = onNode(hasText("Emre Yilmaz") and hasClickAction()).getUnclippedBoundsInRoot()
            assertTrue(first.bottom <= list.bottom && second.top < list.bottom, "$window, $fontScale: $first, $second in $list")
        }
    }

    /** A wide low window has the button in the title: a usual name must not be cut there, nor the title of the evaluation. */
    @Test
    fun `In a wide low window at 200 percent text the button shows a usual name`() =
        listOf("Emre Yilmaz", "Christopher Weissmann").forEach { name ->
            val state = usualNames.copy(
                students = usualNames.students.map { if (it.studentId == "s6") it.copy(name = name) else it }.toImmutableList(),
            )
            runPage(width = 1000, height = 400, contentHeight = 352, CriteriaTreeLayout.Desktop, fontScale = 2f, state) {
                assertFalse(isCut(hasText("Continue with $name")), name)
                assertFalse(isCut(hasText("Term 1 oral") and isHeading()), "title beside $name")
            }
        }

    @Test
    fun `A wide low window leaves room for the students also with long names`() = listOf(
        840 to 312,
        1000 to 352,
    ).forEach { (width, height) ->
        runPage(width, height = 400, contentHeight = height, CriteriaTreeLayout.Desktop, fontScale = 2f, longNames) {
            assertTrue(listBounds().height >= 160.dp, "$width x $height: ${listBounds()}")
            assertEquals(height.dp, listBounds().bottom, "no button below the list")
        }
    }

    @Test
    fun `What the title leaves out is the first item of the list`() = runPage(GradingTestWindow.SidewaysGestures, 2f, longNames) {
        onNode(isHeading() and hasText(LONG_NAME)).assertIsDisplayed()
        val list = listBounds()
        val wholeName = onNode(!isHeading() and hasText(LONG_NAME)).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(wholeName.top >= list.top, "$wholeName in $list")
        onNode(hasText("0 of 6 students done", substring = true)).assertExists()
    }

    @Test
    fun `At 100 percent text upright the title keeps its second line`() = runPage(GradingTestWindow.UprightWider, 1f, usualNames) {
        assertEquals(73.dp, listBounds().top)
        assertEquals(73.dp, GradingTestWindow.UprightWider.contentHeight.dp - listBounds().bottom)
        val subtitle = onNode(hasText("Class 9b · Essay · 2 of 6 students done")).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(subtitle.bottom <= listBounds().top)
        onNodeWithContentDescription("Back to evaluations").assertIsDisplayed()
    }

    private fun assertRoom(window: GradingTestWindow, fontScale: Float, minRoom: Dp) = runPage(window, fontScale, longNames) {
        val list = listBounds()
        val sizes = "$window, $fontScale: title ${list.top}, students ${list.height}, button ${window.contentHeight.dp - list.bottom}"
        assertTrue(list.height >= minRoom, "$sizes, needs $minRoom")
    }

    private fun ComposeUiTest.listBounds() = onNode(hasScrollAction()).getUnclippedBoundsInRoot()

    /** Not by `isLineEllipsized`: it is always false on the desktop. */
    private fun ComposeUiTest.isCut(matcher: SemanticsMatcher): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        onNode(matcher, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().run {
            multiParagraph.didExceedMaxLines || (lineCount == 1 && ceil(multiParagraph.maxIntrinsicWidth) > size.width)
        }
    }

    private fun runPage(window: GradingTestWindow, fontScale: Float, uiState: EvaluationUIState, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = window.windowWidth, height = window.windowHeight) {
            setContent { Page(window.contentWidth, window.contentHeight, CriteriaTreeLayout.Phone, fontScale, uiState) }
            waitForIdle()
            block()
        }

    private fun runPage(
        width: Int,
        height: Int,
        contentHeight: Int,
        layout: CriteriaTreeLayout,
        fontScale: Float,
        uiState: EvaluationUIState,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent { Page(width, contentHeight, layout, fontScale, uiState) }
        waitForIdle()
        block()
    }

    @Composable
    private fun Page(width: Int, height: Int, layout: CriteriaTreeLayout, fontScale: Float, uiState: EvaluationUIState) =
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            AppTheme {
                Box(Modifier.size(width.dp, height.dp)) {
                    EvaluationContent(uiState, layout, EvaluationCallbacks(), remember { SnackbarHostState() })
                }
            }
        }

    private companion object {
        const val LONG_NAME = "Presentation of the reading project, second term, with a short discussion"
        val usualNames = EvaluationPreviewData.evaluation(name = "Term 1 oral", rubricName = "Essay")

        /** The button names the next student, who has the longest name too. */
        val longNames = EvaluationPreviewData.evaluation(
            name = LONG_NAME,
            className = EvaluationPreviewData.LONG_CLASS_NAME,
            rubricName = "Essay on the causes of the First World War, years 11 and 12",
            students = EvaluationPreviewData.students
                .mapIndexed { index, student ->
                    student.copy(
                        name = if (index == 0) "Maximilian Alexander von Hohenstein-Liebenfels" else student.name,
                        status = EvaluationPreviewData.students[INDEX_IN_PROGRESS].status,
                    )
                }.toImmutableList(),
        )
        const val INDEX_IN_PROGRESS = 3
    }
}
