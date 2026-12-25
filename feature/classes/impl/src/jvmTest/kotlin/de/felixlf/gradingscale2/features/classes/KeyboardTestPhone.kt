package de.felixlf.gradingscale2.features.classes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val STATUS_BAR = 28
private const val KEYBOARD_STEP = 17

/** Longer than the wait for a keyboard that stands still, and than the scrolling after it. */
private const val SETTLING_MILLIS = 1_000L

/** Above the text of a field, also of an outlined one. */
private const val FIELD_PADDING = 16f

/**
 * A phone whose keyboard slides in and out, for whole pages and sheets; one pixel is one dp. [keyboard] is the height with
 * the strips above and below the keys, as measured on an emulator.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal data class KeyboardTestPhone(val width: Int, val height: Int, val keyboard: Int, val fontScale: Float = 1f) {
    private var openHeight by mutableIntStateOf(0)

    fun run(content: @Composable () -> Unit, check: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = height) {
        openHeight = 0
        val insets = KeyboardInsets { openHeight }
        setContent {
            CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f, fontScale)) {
                // Stands for the navigation, which keeps every page above the keyboard.
                AppTheme { Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime)) { content() } }
            }
        }
        waitForIdle()
        check()
    }

    /** A focused field keeps the focus in every frame: a new parent around it would drop focus and text for a moment. */
    fun ComposeUiTest.slideKeyboardTo(height: Int = keyboard) {
        val focusedBefore = focusedFields()
        while (openHeight != height) {
            openHeight = if (openHeight < height) minOf(height, openHeight + KEYBOARD_STEP) else maxOf(height, openHeight - KEYBOARD_STEP)
            mainClock.advanceTimeByFrame()
            assertEquals(focusedBefore, focusedFields(), "fields with the focus at $openHeight dp of ${this@KeyboardTestPhone}")
        }
        settle()
    }

    /** The focus and not a tap: it also scrolls the outer one of two scrolling areas. */
    fun ComposeUiTest.focusField(field: SemanticsMatcher) {
        if (onAllNodes(field).fetchSemanticsNodes().isEmpty()) onAllNodes(hasScrollToIndexAction())[0].performScrollToNode(field)
        onNode(field).performSemanticsAction(SemanticsActions.RequestFocus)
        settle()
        assertEquals(1, focusedFields(), "fields with the focus on $this")
    }

    fun ComposeUiTest.tapCenterOf(node: SemanticsNode) {
        onNode(isRoot() and hasAnyDescendant(hasSetTextAction())).performTouchInput { click(node.boundsInRoot.center) }
        settle()
    }

    fun ComposeUiTest.settle() {
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
    }

    fun ComposeUiTest.focusedFields(): Int = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size

    fun ComposeUiTest.focusedField(): SemanticsNode = onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode()

    /** The whole field; one that is higher than the room fills it, with the line of the cursor in it. */
    fun ComposeUiTest.assertSeesField() {
        val field = focusedField()
        val visible = field.boundsInRoot
        if (visible.height == field.size.height.toFloat()) return
        val room = generateSequence(field.parent) { it.parent }
            .first { SemanticsProperties.VerticalScrollAxisRange in it.config }.boundsInRoot
        val message = "${field.size.height} dp of ${field.boundsInRoot} in $room on ${this@KeyboardTestPhone}"
        assertTrue(field.size.height > room.height, message)
        assertEquals(room.height, visible.height, message)
        val cursor = field.cursorLine()
        assertTrue(cursor.start >= room.top && cursor.endInclusive <= room.bottom, "The cursor is at $cursor: $message")
    }

    private fun SemanticsNode.cursorLine(): ClosedFloatingPointRange<Float> {
        val layouts = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val line = layout.getLineForOffset(config[SemanticsProperties.TextSelectionRange].end)
        val textTop = positionInRoot.y + minOf(FIELD_PADDING, (size.height - layout.size.height) / 2f)
        return (textTop + layout.getLineTop(line))..(textTop + layout.getLineBottom(line))
    }

    /** As on the real platforms, a dialog that stands above the keyboard is not told of it. */
    private class KeyboardInsets(private val keyboard: () -> Int) : PlatformWindowInsets {
        override val statusBars = PlatformInsets(top = STATUS_BAR)
        override val systemBars = PlatformInsets(top = STATUS_BAR)
        override val ime = PlatformInsets(getBottom = { keyboard() })

        override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets = if (ime) KeyboardInsets { 0 } else this
    }

    companion object {
        /** With gestures, at 100 % and 200 % text; then once with three buttons and once with a low keyboard. */
        val sideways = listOf(1f, 2f).flatMap { fontScale ->
            listOf(KeyboardTestPhone(640, 360, keyboard = 235, fontScale), KeyboardTestPhone(914, 411, keyboard = 261, fontScale))
        } + KeyboardTestPhone(640, 360, keyboard = 200) + KeyboardTestPhone(640, 360, keyboard = 170)

        val upright = KeyboardTestPhone(360, 640, keyboard = 300)
    }
}
