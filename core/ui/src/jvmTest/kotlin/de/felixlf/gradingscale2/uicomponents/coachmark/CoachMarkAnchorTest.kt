package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ELEMENT = "element"

@OptIn(ExperimentalTestApi::class)
class CoachMarkAnchorTest {
    private val target = CoachMarkTarget.CalculatorInputs
    private val coachMarks = FakeCoachMarks()
    private val anchors = coachMarks.anchors

    private fun ComposeUiTest.show(content: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalCoachMarks provides coachMarks, LocalDensity provides Density(1f), content = content)
    }

    @Test
    fun withoutAnApp_theElementIsDrawnAsBefore_andTheHelpButtonDoesNothing() = runComposeUiTest {
        setContent {
            AppTheme {
                Column {
                    Box(Modifier.testTag(ELEMENT).coachMarkAnchor(target).size(40.dp, 30.dp))
                    CoachMarkHelpButton(CoachMarkScreen.GradeScaleList)
                }
            }
        }
        onNodeWithTag(ELEMENT).assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(30.dp)
        onNodeWithContentDescription("Help").performClick()
        assertFalse(anchors.isPlaced(target))
    }

    @Test
    fun theHelpButton_asksForTheMarksOfItsScreen() = runComposeUiTest {
        show { AppTheme { CoachMarkHelpButton(CoachMarkScreen.GradeScaleCalculator) } }

        onNodeWithContentDescription("Help").performClick()

        assertEquals(listOf(CoachMarkScreen.GradeScaleCalculator), coachMarks.replayed)
    }

    @Test
    fun twoElementsOfOneTarget_makeOneFrame_whichShrinksWhenOneGoes() = runComposeUiTest {
        var hasSecond by mutableStateOf(true)
        show {
            Column {
                Box(Modifier.coachMarkAnchor(target).size(40.dp, 30.dp))
                Box(Modifier.coachMarkAnchor(CoachMarkTarget.CalculatorTotalPoints).size(200.dp, 5.dp))
                if (hasSecond) Box(Modifier.coachMarkAnchor(target).size(60.dp, 20.dp))
            }
        }
        runOnIdle { assertEquals(Rect(0f, 0f, 60f, 55f), anchors.boundsInRoot(target)) }

        hasSecond = false

        runOnIdle { assertEquals(Rect(0f, 0f, 40f, 30f), anchors.boundsInRoot(target)) }
    }

    @Test
    fun anElementThatIsRemovedEmptyOrNotReady_isNotPlaced() = runComposeUiTest {
        var isShown by mutableStateOf(true)
        var isReady by mutableStateOf(false)
        var height by mutableStateOf(30.dp)
        show { if (isShown) Box(Modifier.coachMarkAnchor(target, isReady).size(40.dp, height)) }
        fun assertPlaced(isPlaced: Boolean) = runOnIdle {
            assertEquals(isPlaced, anchors.isPlaced(target))
            assertEquals(isPlaced, anchors.boundsInRoot(target) != null)
        }
        assertPlaced(false)
        isReady = true
        assertPlaced(true)
        height = 0.dp
        assertPlaced(false)
        height = 30.dp
        assertPlaced(true)
        isShown = false
        assertPlaced(false)
    }

    /** What a pane scaffold does with a hidden pane: it stays composed and has no place. */
    @Test
    fun anElementThatIsComposedButNoLongerPlaced_isNotPlaced() = runComposeUiTest {
        var isPanePlaced by mutableStateOf(true)
        show {
            Box(
                Modifier.layout { measurable, constraints ->
                    val pane = measurable.measure(constraints)
                    layout(pane.width, pane.height) { if (isPanePlaced) pane.place(0, 0) }
                },
            ) {
                Box(Modifier.coachMarkAnchor(target).size(40.dp, 30.dp))
            }
        }
        runOnIdle { assertTrue(anchors.isPlaced(target)) }

        isPanePlaced = false
        runOnIdle { assertNull(anchors.boundsInRoot(target)) }

        isPanePlaced = true
        runOnIdle { assertEquals(Rect(0f, 0f, 40f, 30f), anchors.boundsInRoot(target)) }
    }

    @Test
    fun aScrolledAwayElement_isPlaced_andItsBoundsFollowTheScrolling() = runComposeUiTest {
        val scrollState = ScrollState(0)
        show {
            Column(Modifier.height(100.dp).verticalScroll(scrollState)) {
                Box(Modifier.size(40.dp, 500.dp))
                Box(Modifier.coachMarkAnchor(target).size(40.dp, 30.dp))
            }
        }
        runOnIdle { assertEquals(Rect(0f, 500f, 40f, 530f), anchors.boundsInRoot(target)) }

        runOnIdle { runBlocking { scrollState.scrollBy(300f) } }

        runOnIdle { assertEquals(Rect(0f, 200f, 40f, 230f), anchors.boundsInRoot(target)) }
    }
}
