package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whoever waits for the end of a movement must never wait for a sheet that stands, or that is gone. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class ModalMotionTest {
    private val motion = ModalMotion()
    private var layout by mutableStateOf<AdaptiveLayout?>(AdaptiveLayout.Phone)
    private var contentHeight by mutableStateOf(200.dp)
    private var keyboard by mutableStateOf(0)
    private var isDismissed = false

    private fun ComposeUiTest.showModal() = setContent {
        val insets = object : PlatformWindowInsets {
            override val ime = PlatformInsets(bottom = keyboard)
        }
        CompositionLocalProvider(LocalPlatformWindowInsets provides insets) {
            layout?.let {
                AdaptiveModal(layout = it, onDismissRequest = { isDismissed = true }, motion = motion) {
                    Spacer(modifier = Modifier.fillMaxWidth().height(contentHeight))
                }
            }
        }
    }

    @Test
    fun `A sheet moves until it stands open, at every height`() = runComposeUiTest {
        assertFalse(motion.isMoving, "nothing is shown")
        mainClock.autoAdvance = false
        showModal()
        repeat(4) { mainClock.advanceTimeByFrame() }
        assertTrue(motion.isMoving, "it slides in")
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(motion.isMoving, "open")

        listOf(420.dp, 2_000.dp, 120.dp).forEach { height ->
            contentHeight = height
            waitForIdle()
            assertFalse(motion.isMoving, "content of $height")
            keyboard = if (keyboard == 0) 250 else 0
            waitForIdle()
            assertFalse(motion.isMoving, "content of $height, keyboard of $keyboard")
        }
    }

    @Test
    fun `A sheet moves out before it asks to be dismissed, and rests when it is gone`() = runComposeUiTest {
        showModal()
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        repeat(4) { mainClock.advanceTimeByFrame() }
        assertTrue(motion.isMoving)
        assertFalse(isDismissed)

        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(isDismissed)
        layout = null
        waitForIdle()
        assertFalse(motion.isMoving)
    }

    @Test
    fun `A sheet that becomes a dialog on its way out does not move any more`() = runComposeUiTest {
        showModal()
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        repeat(4) { mainClock.advanceTimeByFrame() }
        assertTrue(motion.isMoving)

        layout = AdaptiveLayout.Desktop
        mainClock.autoAdvance = true
        waitForIdle()

        assertFalse(motion.isMoving)
    }
}
