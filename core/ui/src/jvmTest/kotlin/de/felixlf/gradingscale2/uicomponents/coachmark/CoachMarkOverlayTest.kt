package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SENTENCE = "Geben Sie die Punkte Ihrer Klausur ein und sehen Sie, wie viele jede Note braucht."

/** The look of one mark: where the bubble goes, and that its buttons are always whole. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class CoachMarkOverlayTest {
    private var pressed = listOf<String>()

    private fun show(
        width: Int = 400,
        height: Int = 800,
        fontScale: Float = 1f,
        step: Int = 0,
        stepCount: Int = 3,
        cutOut: Rect? = Rect(20f, 100f, 380f, 160f),
        insets: PlatformWindowInsets = object : PlatformWindowInsets {},
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale), LocalPlatformWindowInsets provides insets) {
                AppTheme {
                    CoachMarkOverlay(cutOut = { cutOut }) {
                        CoachMarkBubble(SENTENCE, step, stepCount, onNext = { pressed += "next" }, onClose = { pressed += "close" })
                    }
                }
            }
        }
        block()
    }

    private fun ComposeUiTest.button(text: String) = onNode(hasText(text) and hasClickAction())

    private fun DpRect.isInside(width: Int, height: Int) =
        left >= 0.dp && top >= 0.dp && right <= width.dp && bottom <= height.dp && this.width > 0.dp && this.height > 0.dp

    @Test
    fun aMarkInTheMiddle_offersToSkipAndToGoOn() = show(step = 1) {
        onNodeWithText("2 of 3").assertExists()

        button("Next").performClick()
        button("Skip").performClick()

        assertEquals(listOf("next", "close"), pressed)
    }

    @Test
    fun theLastMark_hasOnlyDone() = show(step = 2) {
        onNodeWithText("3 of 3").assertExists()
        button("Skip").assertDoesNotExist()
        button("Next").assertDoesNotExist()

        button("Done").performClick()

        assertEquals(listOf("next"), pressed)
    }

    @Test
    fun aSingleMark_isTheLastOne() = show(step = 0, stepCount = 1) {
        button("Skip").assertDoesNotExist()
        button("Done").assertExists()
    }

    @Test
    fun theCutOut_isWhereTheElementIs_andTheBubbleBelowIt() = show {
        assertEquals(DpRect(20.dp, 100.dp, 380.dp, 160.dp), onNodeWithTag(COACH_MARK_CUT_OUT_TAG).getUnclippedBoundsInRoot())
        assertTrue(onNodeWithText(SENTENCE).getUnclippedBoundsInRoot().top > 160.dp)
    }

    @Test
    fun withoutACutOut_theBubbleIsInTheMiddle() = show(cutOut = null) {
        // It has no place, so it has no bounds either, only a size.
        assertEquals(IntSize.Zero, onNodeWithTag(COACH_MARK_CUT_OUT_TAG).fetchSemanticsNode().size)
        val sentence = onNodeWithText(SENTENCE).getUnclippedBoundsInRoot()
        val next = button("Next").getUnclippedBoundsInRoot()
        // The same padding above the sentence and below the buttons, up to the touch room of a button.
        val offCentre = abs((sentence.top + next.bottom).value / 2 - 400f)
        assertTrue(offCentre <= 8f, "off by $offCentre")
    }

    /** German is the longest language, and 200 % the largest font of the devices. */
    @Test
    fun withHugeGermanText_everyButtonIsWholeInTheWindow() = inGerman {
        val cutOuts = listOf(Rect(0f, 0f, 320f, 90f), Rect(0f, 270f, 320f, 360f), Rect(0f, 0f, 80f, 360f), null)
        listOf(320 to 480, 800 to 360).forEach { (width, height) ->
            cutOuts.forEach { cutOut ->
                show(width, height, fontScale = 2f, cutOut = cutOut) {
                    listOf("Überspringen", "Weiter").forEach { text ->
                        val bounds = button(text).getUnclippedBoundsInRoot()
                        assertTrue(bounds.isInside(width, height), "$text at $bounds in $width x $height, cut-out $cutOut")
                    }
                }
            }
        }
    }

    @Test
    fun theBubble_keepsOutOfTheSystemBars() = show(
        height = 480,
        cutOut = Rect(0f, 100f, 400f, 300f),
        insets = object : PlatformWindowInsets {
            override val systemBars get() = PlatformInsets(bottom = 60)
        },
    ) {
        assertTrue(button("Next").getUnclippedBoundsInRoot().bottom <= 420.dp)
    }

    private fun inGerman(block: () -> Unit) {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.GERMAN)
        try {
            block()
        } finally {
            Locale.setDefault(before)
        }
    }
}
