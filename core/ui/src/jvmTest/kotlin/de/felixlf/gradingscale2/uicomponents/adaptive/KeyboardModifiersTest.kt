package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val KEYBOARD = 170
private const val KEYBOARD_STEP = 10
private const val LOW_WINDOW = 360
private const val FIELD_HEIGHT = 56f

/** Longer than the wait for a keyboard that stands still, and than the scrolling after it. */
private const val SETTLING_MILLIS = 1_000L

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class KeyboardModifiersTest {
    private var keyboard by mutableIntStateOf(0)
    private var keyboardOfWindow by mutableIntStateOf(0)

    private val insets = object : PlatformWindowInsets {
        override val ime = PlatformInsets(getBottom = { keyboard })
    }

    private val insetsOfWindow = object : WindowInsets {
        override fun getBottom(density: Density) = keyboardOfWindow

        override fun getTop(density: Density) = 0

        override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

        override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
    }

    /** Two fields under each other, [spaceAbove] the first one: where they lie decides what the keyboard covers. */
    private fun runFields(spaceAbove: Int, windowHeight: Int = LOW_WINDOW, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 640, height = windowHeight) {
            keyboard = 0
            keyboardOfWindow = 0
            setContent {
                CompositionLocalProvider(
                    LocalPlatformWindowInsets provides insets,
                    LocalKeyboardOfWindow provides insetsOfWindow,
                    LocalDensity provides Density(1f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.ime)
                            .closeKeyboardOnTap(currentKeyboardRoom())
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(Modifier.height(spaceAbove.dp))
                        LabeledTextFieldContent(state = rememberTextFieldState("9b"), label = FIRST)
                        LabeledTextFieldContent(state = rememberTextFieldState("10a"), label = SECOND)
                        Spacer(Modifier.height(400.dp))
                    }
                }
            }
            waitForIdle()
            check()
        }

    private fun ComposeUiTest.fields() = onAllNodes(hasSetTextAction())

    private fun ComposeUiTest.hasFocusedField() = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size == 1

    private fun ComposeUiTest.visibleHeight() = onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().boundsInRoot.height

    private fun ComposeUiTest.openKeyboard(windowBehindJumps: Boolean = false) {
        if (windowBehindJumps) keyboardOfWindow = KEYBOARD
        repeat(KEYBOARD / KEYBOARD_STEP) {
            keyboard += KEYBOARD_STEP
            mainClock.advanceTimeByFrame()
        }
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
    }

    /** From well above the keyboard to partly and fully behind it. */
    private val spacesAbove = listOf(0, 100, 120, 135, 150, 165, 180, 200, 280)

    @Test
    fun `The whole field stands above the keyboard, not only its line of text`() = spacesAbove.forEach { spaceAbove ->
        runFields(spaceAbove) {
            fields()[0].performClick()
            openKeyboard()
            assertEquals(FIELD_HEIGHT, visibleHeight(), "$spaceAbove dp above it")
        }
    }

    /** Android tells the window behind a sheet the final height at once, while the sheet follows the sliding keyboard. */
    @Test
    fun `The whole field stands above a keyboard that the window behind knows first`() = spacesAbove.forEach { spaceAbove ->
        runFields(spaceAbove) {
            fields()[0].performClick()
            openKeyboard(windowBehindJumps = true)
            assertEquals(FIELD_HEIGHT, visibleHeight(), "$spaceAbove dp above it")
        }
    }

    @Test
    fun `The next field comes above the open keyboard as a whole`() = runFields(spaceAbove = 40) {
        fields()[0].performClick()
        openKeyboard()
        fields()[1].performClick()
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        assertEquals(FIELD_HEIGHT, visibleHeight())
    }

    @Test
    fun `A field higher than the room keeps its cursor line in view`() = runDesktopComposeUiTest(width = 640, height = LOW_WINDOW) {
        val lines = (1..12).joinToString("\n") { "Student $it" }
        var fieldTop = 0f
        setContent {
            CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        // The cursor stands behind the last line.
                        state = rememberTextFieldState(lines),
                        lineLimits = TextFieldLineLimits.MultiLine(),
                        modifier = Modifier.keepAboveKeyboard().onGloballyPositioned { fieldTop = it.positionInRoot().y },
                    )
                    Spacer(Modifier.height(400.dp))
                }
            }
        }
        onNode(hasSetTextAction()).performTouchInput { click(bottomCenter - Offset(0f, 24f)) }
        openKeyboard()
        val field = onNode(hasSetTextAction()).fetchSemanticsNode()
        val roomHeight = (LOW_WINDOW - KEYBOARD).toFloat()
        assertTrue(field.size.height > roomHeight, "The field is only ${field.size.height} dp high")
        assertEquals(roomHeight, field.boundsInRoot.height, "It fills the room")
        // 16 dp of padding below the last line of 24 dp.
        val lastLineBottom = fieldTop + field.size.height - 16
        assertTrue(lastLineBottom - 24 >= 0 && lastLineBottom <= roomHeight, "The last line ends at $lastLineBottom")
    }

    /** Compose alone shows the line of text, so a part of the border stays hidden, as before. */
    @Test
    fun `A window of 480 dp scrolls as Compose does`() = runFields(spaceAbove = 280, windowHeight = 480) {
        fields()[0].performClick()
        openKeyboard()
        assertTrue(visibleHeight() < FIELD_HEIGHT, "${visibleHeight()} dp are visible")
    }

    @Test
    fun `A tap beside the field closes the keyboard, a scroll does not`() = runFields(spaceAbove = 40) {
        fields()[0].performClick()
        openKeyboard()
        onRoot().performTouchInput {
            down(Offset(320f, 150f))
            repeat(10) { moveBy(Offset(0f, -5f)) }
            up()
        }
        waitForIdle()
        assertTrue(hasFocusedField(), "after scrolling")
        fields()[1].performClick()
        waitForIdle()
        assertTrue(hasFocusedField(), "after a tap on the other field")
        onNodeWithText(SECOND).performClick()
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
        assertTrue(!hasFocusedField(), "after a tap on the label")
    }

    @Test
    fun `With room for everything a tap beside the field does nothing`() {
        runFields(spaceAbove = 40) { assertTapBesideKeepsFocus() }
        runFields(spaceAbove = 40, windowHeight = 480) {
            fields()[0].performClick()
            openKeyboard()
            assertTapBesideKeepsFocus()
        }
    }

    private fun ComposeUiTest.assertTapBesideKeepsFocus() {
        fields()[0].performClick()
        onNodeWithText(FIRST).performClick()
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
        assertTrue(hasFocusedField())
    }

    private companion object {
        const val FIRST = "Class name"
        const val SECOND = "Another name"
    }
}
