package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

/** Turning the phone changes the form without a new screen: the list must not lose its place (issue #68). */
@OptIn(ExperimentalTestApi::class)
class GradingFormChangeTest {
    private var window by mutableStateOf(GradingTestWindow.UprightWider)
    private val windowInfo = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize get() = IntSize(window.windowWidth, window.windowHeight)
    }

    private var registry = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })

    /** Enough criteria to scroll any of the first ones to the top. */
    private val uiState = GradingPreviewData.lena.copy(
        criteria = (1..CRITERIA_COUNT).map { number ->
            GradingPreviewData.lena.criteria[1].copy(criterionId = "c$number", name = "Criterion $number")
        }.toImmutableList(),
    )

    @Test
    fun `At the top the context appears above the first criterion`() = runScreen(start = UPRIGHT) {
        switchTo(SIDEWAYS)
        onNodeWithContentDescription("Next student").assertIsDisplayed()
        onNodeWithText("3 of 6 graded · saved").assertIsDisplayed()
    }

    @Test
    fun `At the top the first criterion is at the top again without the context`() = runScreen(start = SIDEWAYS) {
        switchTo(UPRIGHT)
        assertEquals("Criterion 1", topCriterion())
        onNodeWithText("Criterion 1").assertIsDisplayed()
    }

    @Test
    fun `There and back at the top`() = runScreen(start = UPRIGHT) {
        switchTo(SIDEWAYS)
        switchTo(UPRIGHT)
        onNodeWithText("Criterion 1").assertIsDisplayed()
        switchTo(SIDEWAYS)
        onNodeWithContentDescription("Next student").assertIsDisplayed()
    }

    @Test
    fun `Dragging at the top while the form changes`() = runScreen(start = UPRIGHT) {
        onNode(hasScrollAction()).performTouchInput {
            down(center)
            moveBy(Offset(0f, 40f))
        }
        switchTo(SIDEWAYS)
        onNodeWithContentDescription("Next student").assertIsDisplayed()
        onNode(hasScrollAction()).performTouchInput { up() }
        waitForIdle()
        onNodeWithContentDescription("Next student").assertIsDisplayed()
    }

    @Test
    fun `Without the context the first thing in the list for a screen reader is a criterion`() = runScreen(start = UPRIGHT) {
        onNode(hasScrollAction()).onChildren().onFirst().assert(hasAnyDescendant(hasText("Criterion 1")))
    }

    @Test
    fun `Scrolled to a criterion it stays when the context appears`() = runScreen(start = UPRIGHT) {
        scrollTo(index = 4)
        assertEquals("Criterion 4", topCriterion())
        switchTo(SIDEWAYS)
        assertEquals("Criterion 4", topCriterion())
    }

    @Test
    fun `Scrolled to a criterion it stays when the context goes`() = runScreen(start = SIDEWAYS) {
        scrollTo(index = 4)
        assertEquals("Criterion 4", topCriterion())
        switchTo(UPRIGHT)
        assertEquals("Criterion 4", topCriterion())
    }

    @Test
    fun `Scrolled to the end of a criterion it stays in both directions`() = runScreen(start = UPRIGHT) {
        scrollTo(index = 4, thenBy = 200f)
        assertEquals("Criterion 4", topCriterion())
        switchTo(SIDEWAYS)
        assertEquals("Criterion 4", topCriterion())
        switchTo(UPRIGHT)
        assertEquals("Criterion 4", topCriterion())
    }

    @Test
    fun `A context that is only half visible gives way to the first criterion`() = runScreen(start = SIDEWAYS) {
        scrollTo(index = 0, thenBy = 20f)
        switchTo(UPRIGHT)
        assertEquals("Criterion 1", topCriterion())
        onNodeWithText("Criterion 1").assertIsDisplayed()
    }

    @Test
    fun `A screen that is created again in the other form keeps its place`() {
        var saved = emptyMap<String, List<Any?>>()
        runScreen(start = UPRIGHT) {
            scrollTo(index = 4)
            saved = registry.performSave()
        }
        runScreen(start = SIDEWAYS, restored = saved) { assertEquals("Criterion 4", topCriterion()) }

        runScreen(start = UPRIGHT) { saved = registry.performSave() }
        runScreen(start = SIDEWAYS, restored = saved) { onNodeWithContentDescription("Next student").assertIsDisplayed() }
    }

    private fun runScreen(start: GradingTestWindow, restored: Map<String, List<Any?>>? = null, check: ComposeUiTest.() -> Unit) {
        window = start
        registry = SaveableStateRegistry(restoredValues = restored, canBeSaved = { true })
        runDesktopComposeUiTest(width = 640, height = 640) {
            setContent {
                CompositionLocalProvider(LocalWindowInfo provides windowInfo, LocalSaveableStateRegistry provides registry) {
                    window.Screen(uiState = uiState, fontScale = 1f)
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

    private fun ComposeUiTest.scrollTo(index: Int, thenBy: Float = 0f) {
        onNode(hasScrollAction()).performScrollToIndex(index)
        onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, thenBy) }
        waitForIdle()
    }

    /** The last criterion whose title is not below the list's top edge: the card that fills this edge. */
    private fun ComposeUiTest.topCriterion(): String {
        val listTop = onNode(hasScrollAction()).getUnclippedBoundsInRoot().top
        return (1..CRITERIA_COUNT).map { "Criterion $it" }.last { name ->
            onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes().any {
                it.positionInRoot.y <= (listTop + TITLE_REACH).value
            }
        }
    }

    private companion object {
        const val CRITERIA_COUNT = 9
        val UPRIGHT = GradingTestWindow.UprightWider
        val SIDEWAYS = GradingTestWindow.SidewaysThreeButtons
        val TITLE_REACH = 40.dp
    }
}
