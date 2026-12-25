package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val STATUS_BAR = 28
private const val FIELD = "Class name"
private const val HANDLE = "handle"

/** Longer than the wait for a height that stands still, and than the movement after it. */
private const val SETTLING_MILLIS = 1_000L

/** What a sheet gives up for its field while the keyboard is open in a low window. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class AppModalBottomSheetKeyboardTest {
    private var keyboard by mutableIntStateOf(0)
    private var isDismissed = false
    private var clicks = 0

    /** iOS, web and desktop: a dialog stands above the keyboard, so the keyboard is hidden from it. */
    private inner class InsetsHiddenFromDialogs(private val isKeyboardHidden: Boolean = false) : PlatformWindowInsets {
        override val statusBars = PlatformInsets(top = STATUS_BAR)
        override val systemBars = PlatformInsets(top = STATUS_BAR)
        override val ime = PlatformInsets(getBottom = { if (isKeyboardHidden) 0 else keyboard })

        override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets =
            if (ime) InsetsHiddenFromDialogs(isKeyboardHidden = true) else this
    }

    /** The opposite: only the sheet knows its keyboard. */
    private inner class InsetsOnlyInDialogs(private val isDialog: Boolean = false) : PlatformWindowInsets {
        override val statusBars = PlatformInsets(top = STATUS_BAR)
        override val systemBars = PlatformInsets(top = STATUS_BAR)
        override val ime = PlatformInsets(getBottom = { if (isDialog) keyboard else 0 })

        override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets =
            if (ime) InsetsOnlyInDialogs(isDialog = true) else this
    }

    private fun runSheet(
        width: Int = 640,
        height: Int = 360,
        topInset: Dp = AppSheetDefaults.MinTopInset,
        insets: PlatformWindowInsets = InsetsHiddenFromDialogs(),
        check: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                AppModalBottomSheet(
                    onDismissRequest = { isDismissed = true },
                    topInset = topInset,
                    dragHandle = { Spacer(Modifier.fillMaxWidth().height(48.dp).testTag(HANDLE)) },
                ) {
                    LabeledTextFieldContent(state = rememberTextFieldState("9b"), label = FIELD)
                    Button(onClick = { clicks++ }) { Text("Add") }
                    Spacer(Modifier.fillMaxWidth().height(2_000.dp))
                }
            }
        }
        waitForIdle()
        onNode(hasSetTextAction()).performClick()
        check()
    }

    private fun ComposeUiTest.slideKeyboardTo(height: Int) {
        while (keyboard != height) {
            keyboard = if (keyboard < height) minOf(height, keyboard + 17) else maxOf(height, keyboard - 17)
            mainClock.advanceTimeByFrame()
            assertEquals(1, focusedFields(), "fields with the focus at $keyboard dp")
        }
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
    }

    private fun ComposeUiTest.focusedFields() = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size

    private fun ComposeUiTest.sheetTop() =
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).getUnclippedBoundsInRoot().top

    private fun ComposeUiTest.labelTop() = onNodeWithText(FIELD).getUnclippedBoundsInRoot().top

    private fun ComposeUiTest.tapAt(position: Offset) {
        onNode(isRoot() and hasAnyDescendant(hasSetTextAction())).performTouchInput { click(position) }
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
    }

    @Test
    fun `The handle and a lower edge give way to the keyboard and come back`() = runSheet(topInset = 40.dp) {
        listOf(170, 235).forEach { height ->
            assertEquals(40.dp, sheetTop())
            assertEquals(88.dp, labelTop(), "below the handle")
            slideKeyboardTo(height)
            onNodeWithTag(HANDLE, useUnmergedTree = true).assertDoesNotExist()
            assertEquals(STATUS_BAR.dp, sheetTop(), "$height dp")
            assertEquals(STATUS_BAR.dp + 8.dp, labelTop(), "$height dp")
            slideKeyboardTo(0)
        }
        onNodeWithTag(HANDLE, useUnmergedTree = true).assertExists()
        assertEquals(40.dp, sheetTop())
        assertEquals(88.dp, labelTop())
    }

    @Test
    fun `The handle also goes when only the sheet knows of the keyboard`() = runSheet(insets = InsetsOnlyInDialogs()) {
        slideKeyboardTo(235)
        onNodeWithTag(HANDLE, useUnmergedTree = true).assertDoesNotExist()
        slideKeyboardTo(0)
        onNodeWithTag(HANDLE, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `The handle stays with the suggestion strip of a hardware keyboard`() = runSheet {
        slideKeyboardTo(64)
        onNodeWithTag(HANDLE, useUnmergedTree = true).assertExists()
        slideKeyboardTo(65)
        onNodeWithTag(HANDLE, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `Upright the keyboard changes nothing in the sheet`() = runSheet(width = 360, height = 640, topInset = 40.dp) {
        slideKeyboardTo(300)
        onNodeWithTag(HANDLE, useUnmergedTree = true).assertExists()
        assertEquals(40.dp, sheetTop())
        tapAt(Offset(100f, 96f))
        assertEquals(1, focusedFields(), "a tap beside the field")
    }

    /** The window behind has a focus manager of its own, which cannot clear this focus. */
    @Test
    fun `A tap beside the field takes the focus from the field in the sheet`() = runSheet {
        slideKeyboardTo(170)
        onNodeWithText("Add").performClick()
        assertEquals(1, clicks, "a button works as before")
        onNode(hasSetTextAction()).performClick()
        val label = onNodeWithText(FIELD).fetchSemanticsNode().boundsInRoot
        tapAt(label.center)
        assertEquals(0, focusedFields())
        assertTrue(!isDismissed)
    }

    @Test
    fun `A tap beside a wide sheet closes it as before`() = runSheet(width = 914, height = 411) {
        slideKeyboardTo(261)
        tapAt(Offset(40f, 100f))
        assertTrue(isDismissed)
    }
}
