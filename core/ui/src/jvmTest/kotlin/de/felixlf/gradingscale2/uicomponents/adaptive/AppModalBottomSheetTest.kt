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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FOOTER = "footer"
private const val FRAME_MILLIS = 16L
private const val SETTLING_MILLIS = 2_000L

@OptIn(ExperimentalTestApi::class)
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
}
