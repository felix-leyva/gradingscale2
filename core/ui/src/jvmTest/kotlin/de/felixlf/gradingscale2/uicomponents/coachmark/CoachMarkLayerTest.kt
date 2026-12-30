package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.screenreader.LocalIsScreenReaderOn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FIELD = "field"
private const val BUTTON = "button"
private const val FIRST = "Start with the exam's total points."
private const val SECOND = "Type points, a percentage or a grade: the rest is calculated."
private const val HEIGHT = 600

/** Longer than the wait of TalkBack after a window came or went. */
private const val SETTLED_MILLIS = 1_500L

/** A screen under marks: a field and a button at the top, and an element that has to be scrolled to. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class CoachMarkLayerTest {
    private val coachMarks = FakeCoachMarks()
    private val marks = coachMarksOf(CoachMarkScreen.GradeScaleCalculator)
    private var step by mutableStateOf<Int?>(null)
    private val pressedNext = mutableListOf<Int>()
    private var clicks by mutableStateOf(0)
    private var keyboardHeight by mutableStateOf(0)
    private val insets = object : PlatformWindowInsets {
        override val ime get() = PlatformInsets(bottom = keyboardHeight)
    }

    private fun show(isScreenReaderOn: Boolean? = null, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 400, height = HEIGHT) {
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalIsScreenReaderOn provides isScreenReaderOn,
                    LocalPlatformWindowInsets provides insets,
                    LocalCoachMarks provides coachMarks,
                ) {
                    AppTheme { MarkedScreen() }
                }
            }
            block()
        }

    @Composable
    private fun MarkedScreen() = CoachMarkLayer(
        mark = step?.let { marks[it] },
        step = step ?: 0,
        stepCount = marks.size,
        anchors = coachMarks.anchors,
        onNext = { from ->
            pressedNext += from
            step = from + 1
        },
        onClose = { step = null },
    ) {
        // Not imePadding(): on a desktop it does not ask LocalPlatformWindowInsets, so the keyboard would cover nothing.
        Column(Modifier.windowInsetsPadding(WindowInsets.ime).verticalScroll(rememberScrollState())) {
            var text by remember { mutableStateOf("before") }
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.testTag(FIELD).coachMarkAnchor(CoachMarkTarget.CalculatorTotalPoints),
            )
            Button(onClick = { clicks++ }, modifier = Modifier.testTag(BUTTON)) { Text("Below") }
            Box(Modifier.height(1_000.dp))
            Box(Modifier.coachMarkAnchor(CoachMarkTarget.CalculatorInputs).fillMaxWidth().height(80.dp))
            Box(Modifier.size(1.dp, 1_000.dp))
        }
    }

    private fun ComposeUiTest.start() {
        step = 0
        waitForIdle()
    }

    private fun ComposeUiTest.cutOut(): Rect = onNodeWithTag(COACH_MARK_CUT_OUT_TAG).fetchSemanticsNode().boundsInRoot

    /** The cut-out is the element with its room: 8 dp above, and 4 dp below unless the window ends there. */
    private fun ComposeUiTest.assertWholeAbove(bottom: Int) {
        val element = coachMarks.anchors.boundsInRoot(CoachMarkTarget.CalculatorInputs)
        assertTrue(element != null && element.top >= 0f && element.bottom <= bottom, "$element above $bottom")
        assertEquals(element.top - 8f, cutOut().top, absoluteTolerance = 1f)
        assertTrue(cutOut().height >= element.height, "${cutOut()}")
    }

    @Test
    fun aMark_showsBesideItsElement_andTheNextOneScrollsToIts() = show {
        start()
        onNodeWithText(FIRST).assertExists()

        onNodeWithText("Next").performClick()

        onNodeWithText(FIRST).assertDoesNotExist()
        onNodeWithText(SECOND).assertExists()
        assertWholeAbove(HEIGHT)
    }

    /** While the next element scrolls into view, the bubble before it still stands there and can be tapped again. */
    @Test
    fun aSecondTapOnTheSameNext_saysTheSameStep() = show {
        start()
        mainClock.autoAdvance = false
        onNodeWithText("Next").performClick()
        repeat(3) { mainClock.advanceTimeByFrame() }
        onNodeWithText(FIRST).assertExists()

        onNodeWithText("Next").performClick()
        mainClock.autoAdvance = true
        waitForIdle()

        onNodeWithText(SECOND).assertExists()
        assertEquals(listOf(0, 0), pressedNext)
    }

    @Test
    fun whileAMarkShows_noTapGetsBelowIt() = show {
        val button = onNodeWithTag(BUTTON).fetchSemanticsNode().boundsInRoot.center
        start()

        tapAt(button)
        tapAt(cutOut().center)
        assertEquals(0, clicks)
        onNodeWithText(FIRST).assertExists()
        onNodeWithTag(FIELD, useUnmergedTree = true).assertIsNotFocused()

        onNodeWithText("Skip").performClick()
        tapAt(button)
        assertEquals(1, clicks)
    }

    private fun ComposeUiTest.tapAt(position: Offset) {
        onNode(isRoot()).performTouchInput { click(position) }
        waitForIdle()
    }

    @Test
    fun whileAMarkShows_theKeyboardFocusStaysInTheBubble() = show {
        onNodeWithTag(FIELD).requestFocus()
        start()

        repeat(6) { index ->
            onNode(isRoot()).performKeyInput {
                if (index < 3) pressKey(Key.Tab) else withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) }
            }
            waitForIdle()
            listOf(FIELD, BUTTON).forEach { onNodeWithTag(it, useUnmergedTree = true).assertIsNotFocused() }
        }
        onNodeWithText("Next").requestFocus()
        onNode(isRoot()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText(SECOND).assertExists()
    }

    /** The merged tree is what a screen reader gets. */
    @Test
    fun whileAMarkShows_onlyTheBubbleIsRead() = show {
        start()
        onNodeWithTag(BUTTON).assertDoesNotExist()

        onNodeWithText("Skip").performClick()
        onNodeWithTag(BUTTON).assertExists()
    }

    @Test
    fun theScreen_keepsItsStateWhenMarksComeAndGo() = show {
        onNodeWithTag(FIELD).performTextReplacement("typed")
        start()
        onNodeWithText("Next").performClick()
        onNodeWithText("Skip").performClick()

        onNodeWithText("typed").assertExists()
    }

    @Test
    fun withAScreenReader_everySentenceGetsTheFocus() = show(isScreenReaderOn = true) {
        start()
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithText(FIRST).assertIsFocused()

        onNodeWithText("Next").performClick()
        mainClock.advanceTimeBy(SETTLED_MILLIS)
        onNodeWithText(SECOND).assertIsFocused()
    }

    /** The keyboard covers what was in view. */
    @Test
    fun anElementThatLosesItsPlace_isScrolledBackOnceTheWindowRests() = show {
        start()
        onNodeWithText("Next").performClick()
        // The first scroll must be over: one that still runs would make up for the keyboard itself.
        waitForIdle()
        assertWholeAbove(HEIGHT)

        keyboardHeight = 100
        mainClock.advanceTimeBy(SETTLED_MILLIS)

        assertWholeAbove(HEIGHT - 100)
        onNodeWithText(SECOND).assertExists()
    }
}
