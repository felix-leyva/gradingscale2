package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FOOTER = "footer"
private const val CONTENT = "content"
private val ABOVE_NAVIGATION_BAR = 640.dp - 48.dp
private const val FRAME_MILLIS = 16L
private const val SETTLING_MILLIS = 2_000L

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class AppModalBottomSheetTest {
    private var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
    private var isShown by mutableStateOf(true)
    private var isLoaded by mutableStateOf(true)

    private fun ComposeUiTest.footerBottom() = onNodeWithTag(FOOTER).getUnclippedBoundsInRoot().bottom

    private fun ComposeUiTest.setSheet() = setContent {
        if (isShown) {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                AppModalBottomSheet(onDismissRequest = {}) {
                    Spacer(modifier = Modifier.fillMaxWidth().height(if (isLoaded) 400.dp else 240.dp))
                    Spacer(modifier = Modifier.fillMaxWidth().height(40.dp).testTag(FOOTER))
                }
            }
        }
    }

    // The failing moment is one frame wide, so the content loads in each of the first frames in turn.
    private fun assertRestoredSheetFits(framesUntilLoaded: Int, isLoadedBeforeFrame: Boolean) = runComposeUiTest {
        registry = SaveableStateRegistry(restoredValues = null) { true }
        isShown = true
        isLoaded = true
        setSheet()
        waitForIdle()
        val opened = footerBottom()

        val saved = registry.performSave()
        isShown = false
        waitForIdle()
        mainClock.autoAdvance = false
        registry = SaveableStateRegistry(saved) { true }
        isLoaded = false
        isShown = true
        repeat(framesUntilLoaded) { mainClock.advanceTimeByFrame() }
        if (isLoadedBeforeFrame) isLoaded = true
        mainClock.advanceTimeBy(FRAME_MILLIS, ignoreFrameDuration = true)
        isLoaded = true
        mainClock.advanceTimeBy(SETTLING_MILLIS)

        assertEquals(opened, footerBottom(), "loaded in frame $framesUntilLoaded, before it: $isLoadedBeforeFrame")
    }

    @Test
    fun `a restored sheet shows its lowest button whenever its content loads`() {
        for (frames in 0..3) {
            assertRestoredSheetFits(framesUntilLoaded = frames, isLoadedBeforeFrame = true)
            assertRestoredSheetFits(framesUntilLoaded = frames, isLoadedBeforeFrame = false)
        }
    }

    /** The clock then has the scrim over the title behind it, never the sheet, and its icons need no change. */
    @Test
    fun `A tall sheet stays below the status bar, also after the phone is turned`() = runDesktopComposeUiTest(width = 360, height = 640) {
        var statusBar by mutableStateOf(52)
        var topInset by mutableStateOf(AppSheetDefaults.MinTopInset)
        var contentHeight by mutableStateOf(2_000.dp)
        setContent {
            val insets = object : PlatformWindowInsets {
                override val statusBars = PlatformInsets(top = statusBar)
                override val systemBars = PlatformInsets(top = statusBar, bottom = 48)
            }
            CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                AppModalBottomSheet(onDismissRequest = {}, topInset = topInset, dragHandle = null) {
                    Spacer(modifier = Modifier.fillMaxWidth().height(contentHeight).testTag(CONTENT))
                }
            }
        }
        mapOf(52 to 52.dp, 24 to 24.dp, 0 to 24.dp, 38 to 38.dp).forEach { (statusBarHeight, expectedTop) ->
            statusBar = statusBarHeight
            waitForIdle()
            assertEquals(expectedTop, sheetTop(), "status bar of $statusBarHeight dp")
            assertEquals(expectedTop, contentTop(), "the status bar must not be added again inside the sheet")
            assertEquals(ABOVE_NAVIGATION_BAR, contentBottom(), "a tall sheet ends above the navigation bar")
        }
        topInset = 40.dp
        waitForIdle()
        assertEquals(40.dp, sheetTop(), "a sheet that stops lower by itself")
        assertEquals(40.dp, contentTop())

        contentHeight = 200.dp
        waitForIdle()
        assertEquals(ABOVE_NAVIGATION_BAR - 200.dp, sheetTop(), "a short sheet is as high as its content")
        assertEquals(ABOVE_NAVIGATION_BAR - 200.dp, contentTop())
        assertEquals(ABOVE_NAVIGATION_BAR, contentBottom())
    }

    /** The coloured surface: Material names it for screen readers. */
    private fun ComposeUiTest.sheetTop() =
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).getUnclippedBoundsInRoot().top

    private fun ComposeUiTest.contentBottom() = onNodeWithTag(CONTENT).getUnclippedBoundsInRoot().bottom

    private fun ComposeUiTest.contentTop() = onNodeWithTag(CONTENT).getUnclippedBoundsInRoot().top
}
